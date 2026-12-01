package com.releasetrace.feedback;

import com.releasetrace.audit.AuditService;
import com.releasetrace.feedback.FeedbackDtos.CategoryCount;
import com.releasetrace.feedback.FeedbackDtos.CommentEntry;
import com.releasetrace.feedback.FeedbackDtos.FeedbackLinkResponse;
import com.releasetrace.feedback.FeedbackDtos.FeedbackSummaryResponse;
import com.releasetrace.feedback.FeedbackDtos.PublicFeedbackResponse;
import com.releasetrace.feedback.FeedbackDtos.ReleaseRating;
import com.releasetrace.notification.MailNotificationService;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class FeedbackService {

    private static final Set<String> CATEGORIES =
            Set.of("QUALITY", "COMMUNICATION", "DELIVERY_SPEED", "OTHER");
    private static final SecureRandom RANDOM = new SecureRandom();

    private final JdbcTemplate jdbcTemplate;
    private final MailNotificationService mail;
    private final AuditService auditService;
    private final String baseUrl;

    public FeedbackService(JdbcTemplate jdbcTemplate, MailNotificationService mail,
                           AuditService auditService,
                           @Value("${release-trace.feedback.base-url:http://localhost:5173}") String baseUrl) {
        this.jdbcTemplate = jdbcTemplate;
        this.mail = mail;
        this.auditService = auditService;
        this.baseUrl = baseUrl;
    }

    @Transactional
    public FeedbackLinkResponse createRequest(UUID organizationId, UUID releaseRecordId, UUID stakeholderUserId) {
        Integer releaseOwned = jdbcTemplate.queryForObject(
                "SELECT count(*) FROM release_records WHERE id = ? AND organization_id = ?",
                Integer.class, releaseRecordId, organizationId);
        if (releaseOwned == null || releaseOwned == 0) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Release not found");
        }
        Map<String, Object> stakeholder = jdbcTemplate.queryForMap(
                "SELECT email FROM users WHERE id = ? AND organization_id = ?", stakeholderUserId, organizationId);

        byte[] raw = new byte[32];
        RANDOM.nextBytes(raw);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(raw);
        String tokenHash = sha256(token);
        UUID id = UUID.randomUUID();
        Instant now = Instant.now();
        Instant expiresAt = now.plus(7, ChronoUnit.DAYS);
        jdbcTemplate.update("""
                INSERT INTO feedback_requests
                    (id, release_record_id, organization_id, stakeholder_user_id, token_hash,
                     status, expires_at, created_at)
                VALUES (?, ?, ?, ?, ?, 'SENT', ?, ?)
                """, id, releaseRecordId, organizationId, stakeholderUserId, tokenHash,
                Timestamp.from(expiresAt), Timestamp.from(now));

        String link = baseUrl + "/feedback/" + token;
        String recipient = String.valueOf(stakeholder.get("email"));
        MailNotificationService.MailDeliveryResult result = mail.sendNotification(recipient,
                "Release feedback requested",
                "Share your feedback on this release:\n\n" + link + "\n\nThis one-time link expires "
                        + expiresAt + ".");
        jdbcTemplate.update("""
                INSERT INTO email_delivery_attempts
                    (id, feedback_request_id, recipient_email, subject, delivery_status,
                     attempt_number, error_summary, created_at, sent_at)
                VALUES (?, ?, ?, ?, ?, 1, ?, ?, ?)
                """, UUID.randomUUID(), id, recipient, "Release feedback requested",
                result == MailNotificationService.MailDeliveryResult.SENT ? "SENT" : "FAILED",
                result == MailNotificationService.MailDeliveryResult.SENT ? null : result.name(),
                Timestamp.from(now), result == MailNotificationService.MailDeliveryResult.SENT
                        ? Timestamp.from(now) : null);
        return new FeedbackLinkResponse(token, link, expiresAt);
    }

    @Transactional(readOnly = true)
    public PublicFeedbackResponse getPublic(String token) {
        String hash = sha256(token);
        List<Map<String, Object>> rows = jdbcTemplate.queryForList("""
                SELECT fr.status, fr.expires_at, rr.release_id, rr.repository_name
                FROM feedback_requests fr
                JOIN release_records rr ON rr.id = fr.release_record_id
                WHERE fr.token_hash = ?
                """, hash);
        if (rows.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Feedback link not found");
        }
        Map<String, Object> row = rows.get(0);
        String status = String.valueOf(row.get("status"));
        Instant expiresAt = ((Timestamp) row.get("expires_at")).toInstant();
        String state = "ANSWERED".equals(status) ? "ANSWERED"
                : expiresAt.isBefore(Instant.now()) ? "EXPIRED" : status;
        String releaseId = String.valueOf(row.get("release_id"));
        String summary = "Release " + releaseId + " · " + row.get("repository_name");
        return new PublicFeedbackResponse(releaseId, summary, expiresAt, state);
    }

    @Transactional
    public void answer(String token, int rating, String category, String comment) {
        if (rating < 1 || rating > 5) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "rating must be between 1 and 5");
        }
        if (category == null || !CATEGORIES.contains(category)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "category is not recognised");
        }
        String hash = sha256(token);
        List<Map<String, Object>> rows = jdbcTemplate.queryForList("""
                SELECT id, status, expires_at, organization_id
                FROM feedback_requests WHERE token_hash = ? FOR UPDATE
                """, hash);
        if (rows.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Feedback link not found");
        }
        Map<String, Object> row = rows.get(0);
        String status = String.valueOf(row.get("status"));
        if ("ANSWERED".equals(status)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Feedback link has already been used");
        }
        Instant expiresAt = ((Timestamp) row.get("expires_at")).toInstant();
        if (expiresAt.isBefore(Instant.now())) {
            jdbcTemplate.update("UPDATE feedback_requests SET status = 'EXPIRED' WHERE id = ?", row.get("id"));
            throw new ResponseStatusException(HttpStatus.GONE, "Feedback link has expired");
        }
        jdbcTemplate.update("""
                UPDATE feedback_requests
                SET status = 'ANSWERED', rating = ?, category = ?, comment = ?, answered_at = ?
                WHERE id = ?
                """, rating, category, comment, Timestamp.from(Instant.now()), row.get("id"));
        auditService.record((UUID) row.get("organization_id"), null, "FEEDBACK_SUBMITTED",
                "FEEDBACK", String.valueOf(row.get("id")), category + " · " + rating + "/5");
    }

    @Transactional(readOnly = true)
    public FeedbackSummaryResponse summary(UUID organizationId) {
        List<Map<String, Object>> rows = jdbcTemplate.queryForList("""
                SELECT rr.release_id, rr.repository_name, u.stakeholder_type, fr.rating, fr.category,
                       fr.comment, fr.answered_at
                FROM feedback_requests fr
                JOIN release_records rr ON rr.id = fr.release_record_id
                JOIN users u ON u.id = fr.stakeholder_user_id
                WHERE fr.organization_id = ? AND fr.status = 'ANSWERED'
                ORDER BY fr.answered_at DESC
                """, organizationId);

        long responseCount = rows.size();
        double average = rows.stream().mapToInt(row -> ((Number) row.get("rating")).intValue()).average().orElse(0);

        Map<String, List<Integer>> ratingsByRelease = new LinkedHashMap<>();
        for (Map<String, Object> row : rows) {
            ratingsByRelease.computeIfAbsent(String.valueOf(row.get("release_id")), key -> new ArrayList<>())
                    .add(((Number) row.get("rating")).intValue());
        }
        List<ReleaseRating> perRelease = ratingsByRelease.entrySet().stream()
                .map(entry -> new ReleaseRating(entry.getKey(),
                        entry.getValue().stream().mapToInt(Integer::intValue).average().orElse(0),
                        entry.getValue().size()))
                .toList();

        Map<String, Long> categoryCounts = new HashMap<>();
        for (Map<String, Object> row : rows) {
            categoryCounts.merge(String.valueOf(row.get("category")), 1L, Long::sum);
        }
        List<CategoryCount> categories = categoryCounts.entrySet().stream()
                .sorted(Comparator.comparingLong((Map.Entry<String, Long> entry) -> entry.getValue()).reversed())
                .map(entry -> new CategoryCount(entry.getKey(), entry.getValue()))
                .toList();

        List<CommentEntry> comments = rows.stream()
                .filter(row -> row.get("comment") != null && !String.valueOf(row.get("comment")).isBlank())
                .limit(10)
                .map(row -> new CommentEntry(String.valueOf(row.get("release_id")),
                        String.valueOf(row.get("stakeholder_type")),
                        ((Number) row.get("rating")).intValue(),
                        String.valueOf(row.get("category")),
                        String.valueOf(row.get("comment")),
                        ((Timestamp) row.get("answered_at")).toInstant()))
                .toList();

        return new FeedbackSummaryResponse(average, responseCount, perRelease, categories, comments);
    }

    private String sha256(String value) {
        try {
            return java.util.HexFormat.of().formatHex(
                    MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is unavailable", exception);
        }
    }
}