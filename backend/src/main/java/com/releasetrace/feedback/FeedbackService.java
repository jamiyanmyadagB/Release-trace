package com.releasetrace.feedback;

import com.releasetrace.feedback.FeedbackDtos.CategoryCount;
import com.releasetrace.feedback.FeedbackDtos.FeedbackSummary;
import com.releasetrace.feedback.FeedbackDtos.PublicFeedbackView;
import com.releasetrace.feedback.FeedbackDtos.RecentComment;
import com.releasetrace.feedback.FeedbackDtos.ReleaseRating;
import com.releasetrace.identity.AppUser;
import com.releasetrace.identity.AppUserRepository;
import com.releasetrace.identity.Organization;
import com.releasetrace.release.ReleaseRecord;
import com.releasetrace.release.ReleaseRepository;
import io.micrometer.core.instrument.MeterRegistry;
import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.MailException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;

@Service
public class FeedbackService {
    private static final Duration TOKEN_LIFETIME = Duration.ofDays(14);
    private static final List<FeedbackRequestStatus> ACTIVE_STATUSES =
            List.of(FeedbackRequestStatus.PENDING, FeedbackRequestStatus.SENT);
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    private final FeedbackRequestRepository requests;
    private final EmailDeliveryAttemptRepository deliveries;
    private final AppUserRepository users;
    private final ReleaseRepository releases;
    private final JavaMailSender mailSender;
    private final MeterRegistry meterRegistry;
    private final Clock clock;
    private final String smtpHost;
    private final String publicBaseUrl;
    private final String mailFrom;

    public FeedbackService(FeedbackRequestRepository requests,
                           EmailDeliveryAttemptRepository deliveries,
                           AppUserRepository users,
                           ReleaseRepository releases,
                           JavaMailSender mailSender,
                           MeterRegistry meterRegistry,
                           Clock clock,
                           @Value("${spring.mail.host:}") String smtpHost,
                           @Value("${APP_PUBLIC_URL:http://localhost:5173}") String publicBaseUrl,
                           @Value("${MAIL_FROM:release-trace@example.test}") String mailFrom) {
        this.requests = requests;
        this.deliveries = deliveries;
        this.users = users;
        this.releases = releases;
        this.mailSender = mailSender;
        this.meterRegistry = meterRegistry;
        this.clock = clock;
        this.smtpHost = smtpHost;
        this.publicBaseUrl = publicBaseUrl.replaceAll("/+$", "");
        this.mailFrom = mailFrom;
    }

    @Transactional
    public FeedbackDtos.RequestBatchResult requestForRelease(UUID organizationId, String releaseId) {
        ReleaseRecord release = releases.findByOrganization_IdAndReleaseId(organizationId, releaseId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Release not found"));
        List<AppUser> recipients = users.findAllByOrganization_IdAndNotificationsEnabledTrueOrderByCreatedAtAsc(organizationId)
                .stream().filter(user -> user.getStakeholderType() != null).toList();
        int requested = 0;
        int alreadyActive = 0;
        int sent = 0;
        int failed = 0;
        Instant now = clock.instant();

        for (AppUser recipient : recipients) {
            if (requests.existsByReleaseRecord_IdAndStakeholderUser_IdAndStatus(
                    release.getId(), recipient.getId(), FeedbackRequestStatus.ANSWERED)) {
                alreadyActive++;
                continue;
            }
            var active = requests
                    .findFirstByReleaseRecord_IdAndStakeholderUser_IdAndStatusInAndExpiresAtAfterOrderByCreatedAtDesc(
                            release.getId(), recipient.getId(), ACTIVE_STATUSES, now);
            boolean retry = false;
            if (active.isPresent()) {
                var priorDelivery = deliveries.findFirstByFeedbackRequest_IdOrderByAttemptNumberDesc(active.get().getId());
                if (priorDelivery.isPresent() && priorDelivery.get().getDeliveryStatus() == EmailDeliveryStatus.FAILED) {
                    active.get().markExpired();
                    retry = true;
                } else {
                    alreadyActive++;
                    continue;
                }
            }

            String rawToken = newRawToken();
            FeedbackRequest request = requests.save(new FeedbackRequest(release, recipient.getOrganization(), recipient,
                    sha256(rawToken), now, now.plus(TOKEN_LIFETIME)));
            String subject = "[" + release.getReleaseId() + "] How did this release go?";
            EmailDeliveryAttempt delivery = deliveries.save(new EmailDeliveryAttempt(request, recipient.getEmail(),
                    subject, retry ? EmailDeliveryStatus.RETRYING : EmailDeliveryStatus.PENDING, 1, now));
            requested++;
            meterRegistry.counter("feedback_requested").increment();

            if (smtpHost == null || smtpHost.isBlank()) {
                delivery.markFailed("SMTP not configured");
                failed++;
                continue;
            }
            try {
                sendFeedbackEmail(recipient, release, rawToken, subject);
                request.markSent();
                delivery.markSent(clock.instant());
                sent++;
            } catch (MessagingException | MailException | IllegalArgumentException ex) {
                // Store a safe diagnostic only; exception text may contain host/user configuration.
                delivery.markFailed("SMTP delivery failed; check server configuration");
                failed++;
            }
        }
        return new FeedbackDtos.RequestBatchResult(release.getReleaseId(), recipients.size(), requested,
                alreadyActive, sent, failed);
    }

    @Transactional
    public PublicFeedbackView getPublicFeedback(String rawToken) {
        FeedbackRequest request = findByRawToken(rawToken);
        if (expireIfNeeded(request)) {
            requests.save(request);
            return new PublicFeedbackView(null, "This feedback link has expired.", request.getExpiresAt(), null, "EXPIRED");
        }
        if (request.getStatus() == FeedbackRequestStatus.ANSWERED) {
            return new PublicFeedbackView(null, "Thank you. Feedback has already been submitted.",
                    request.getExpiresAt(), null, "ANSWERED");
        }
        ReleaseRecord release = request.getReleaseRecord();
        return new PublicFeedbackView(release.getReleaseId(), publicSummary(release), request.getExpiresAt(),
                request.getStakeholderUser().getStakeholderType().name(), "OPEN");
    }

    @Transactional(noRollbackFor = ResponseStatusException.class)
    public void submitPublicFeedback(String rawToken, FeedbackDtos.SubmitFeedbackRequest input) {
        FeedbackRequest request = findByRawToken(rawToken);
        if (expireIfNeeded(request)) {
            requests.save(request);
            throw new ResponseStatusException(HttpStatus.GONE, "Feedback link has expired");
        }
        if (request.getStatus() == FeedbackRequestStatus.ANSWERED) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Feedback has already been submitted");
        }
        if (request.getStatus() != FeedbackRequestStatus.PENDING && request.getStatus() != FeedbackRequestStatus.SENT) {
            throw new ResponseStatusException(HttpStatus.GONE, "Feedback link is not active");
        }
        String comment = input.comment() == null ? null : input.comment().strip();
        if (comment != null && comment.isEmpty()) {
            comment = null;
        }
        request.answer(input.rating(), input.category(), comment, clock.instant());
        requests.save(request);
        meterRegistry.counter("feedback_received").increment();
    }

    @Transactional(readOnly = true)
    public FeedbackSummary summary(UUID organizationId) {
        return summarize(requests.findAllByOrganization_IdAndStatusOrderByAnsweredAtDesc(
                organizationId, FeedbackRequestStatus.ANSWERED));
    }

    @Transactional(readOnly = true)
    public FeedbackSummary summaryForRelease(UUID organizationId, String releaseId) {
        ReleaseRecord release = releases.findByOrganization_IdAndReleaseId(organizationId, releaseId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Release not found"));
        List<FeedbackRequest> answered = requests
                .findAllByOrganization_IdAndReleaseRecord_IdOrderByCreatedAtDesc(organizationId, release.getId())
                .stream().filter(item -> item.getStatus() == FeedbackRequestStatus.ANSWERED).toList();
        return summarize(answered);
    }

    private FeedbackSummary summarize(List<FeedbackRequest> answered) {
        BigDecimal average = answered.isEmpty() ? BigDecimal.ZERO : BigDecimal.valueOf(
                answered.stream().mapToInt(FeedbackRequest::getRating).average().orElse(0))
                .setScale(2, RoundingMode.HALF_UP);
        Map<String, List<FeedbackRequest>> byRelease = new java.util.LinkedHashMap<>();
        Map<FeedbackCategory, Long> categoryCounts = new EnumMap<>(FeedbackCategory.class);
        for (FeedbackRequest item : answered) {
            byRelease.computeIfAbsent(item.getReleaseRecord().getReleaseId(), ignored -> new ArrayList<>()).add(item);
            categoryCounts.merge(item.getCategory(), 1L, Long::sum);
        }
        List<ReleaseRating> releaseRatings = byRelease.entrySet().stream().map(entry -> {
            List<FeedbackRequest> values = entry.getValue();
            BigDecimal releaseAverage = BigDecimal.valueOf(values.stream().mapToInt(FeedbackRequest::getRating)
                    .average().orElse(0)).setScale(2, RoundingMode.HALF_UP);
            return new ReleaseRating(entry.getKey(), releaseAverage, values.size());
        }).toList();
        List<CategoryCount> categories = categoryCounts.entrySet().stream()
                .sorted(Map.Entry.<FeedbackCategory, Long>comparingByValue().reversed())
                .map(entry -> new CategoryCount(entry.getKey(), entry.getValue())).toList();
        List<RecentComment> comments = answered.stream()
                .filter(item -> item.getComment() != null && !item.getComment().isBlank())
                .sorted(Comparator.comparing(FeedbackRequest::getAnsweredAt).reversed())
                .limit(5)
                .map(item -> new RecentComment(item.getReleaseRecord().getReleaseId(),
                        item.getStakeholderUser().getStakeholderType().name(), item.getRating(), item.getCategory(),
                        item.getComment(), item.getAnsweredAt()))
                .toList();
        return new FeedbackSummary(average, answered.size(), releaseRatings, categories, comments);
    }

    private FeedbackRequest findByRawToken(String rawToken) {
        if (rawToken == null || rawToken.isBlank()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Feedback link not found");
        }
        return requests.findByTokenHash(sha256(rawToken))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Feedback link not found"));
    }

    private boolean expireIfNeeded(FeedbackRequest request) {
        if ((request.getStatus() == FeedbackRequestStatus.PENDING || request.getStatus() == FeedbackRequestStatus.SENT)
                && !request.getExpiresAt().isAfter(clock.instant())) {
            request.markExpired();
            return true;
        }
        return request.getStatus() == FeedbackRequestStatus.EXPIRED;
    }

    @Transactional(readOnly = true)
    public FeedbackDtos.EmailPreview previewEmail(UUID organizationId, String releaseId, UUID stakeholderUserId) {
        ReleaseRecord release = releases.findByOrganization_IdAndReleaseId(organizationId, releaseId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Release not found"));
        AppUser recipient = users.findByIdAndOrganization_Id(stakeholderUserId, organizationId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));
        String subject = "[" + release.getReleaseId() + "] How did this release go?";
        String body = "Hello " + recipient.getFullName() + ",\n\n" + emailSummary(release, recipient)
                + "\n\nShare feedback (link expires in 14 days): "
                + publicBaseUrl + "/feedback/[single-use-token]";
        return new FeedbackDtos.EmailPreview(release.getReleaseId(),
                recipient.getStakeholderType().name(), maskEmail(recipient.getEmail()), subject, body,
                recipient.isNotificationsEnabled());
    }

    private static String maskEmail(String email) {
        int at = email.indexOf('@');
        if (at <= 0) return "[redacted]";
        return email.substring(0, 1) + "***" + email.substring(at);
    }

    private void sendFeedbackEmail(AppUser recipient, ReleaseRecord release, String token, String subject)
            throws MessagingException {
        String summary = emailSummary(release, recipient);
        String link = publicBaseUrl + "/feedback/" + token;
        MimeMessage message = mailSender.createMimeMessage();
        MimeMessageHelper helper = new MimeMessageHelper(message, true, StandardCharsets.UTF_8.name());
        helper.setFrom(mailFrom);
        helper.setTo(recipient.getEmail());
        helper.setSubject(subject);
        helper.setText("Hello " + recipient.getFullName() + ",\n\n" + summary
                        + "\n\nShare feedback (link expires in 14 days): " + link,
                "<html><body><p>Hello " + html(recipient.getFullName()) + ",</p><p>"
                        + html(summary) + "</p><p><a href=\"" + html(link)
                        + "\">Share feedback</a> (link expires in 14 days).</p></body></html>");
        mailSender.send(message);
    }

    private static String emailSummary(ReleaseRecord release, AppUser recipient) {
        return switch (recipient.getStakeholderType()) {
            case DEVELOPER, TESTER, SECURITY -> "Release " + release.getReleaseId() + " was recorded for repository "
                    + release.getRepositoryName() + ", commit " + release.getCommitSha() + ", pipeline "
                    + release.getPipelineId() + ". Please share your perspective on this delivery.";
            case CLIENT -> "Release " + release.getReleaseId() + " was recorded for " + release.getRepositoryName()
                    + ". Please tell us how the delivery worked for you.";
            case EXECUTIVE -> "Release " + release.getReleaseId() + " was recorded for " + release.getRepositoryName()
                    + ". Your feedback helps us improve delivery outcomes.";
            case LEGAL -> "A release record " + release.getReleaseId() + " is available for "
                    + release.getRepositoryName() + ". Please share any feedback relevant to your review.";
        };
    }

    private static String publicSummary(ReleaseRecord release) {
        return "Release " + release.getReleaseId() + " was recorded for " + release.getRepositoryName()
                + ". Share your perspective on quality, communication, or delivery speed.";
    }

    private static String newRawToken() {
        byte[] bytes = new byte[32];
        SECURE_RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private static String sha256(String value) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException impossible) {
            throw new IllegalStateException("SHA-256 is unavailable", impossible);
        }
    }

    private static String html(String value) {
        return value.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
                .replace("\"", "&quot;").replace("'", "&#39;");
    }
}
