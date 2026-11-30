package com.releasetrace.feedback;

import com.releasetrace.feedback.FeedbackDtos.EmailPreview;
import com.releasetrace.identity.AuthenticatedUser;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/v1/emails")
@PreAuthorize("hasRole('ADMIN')")
public class EmailController {
    private final JdbcTemplate jdbcTemplate;
    private final FeedbackService feedbackService;

    public EmailController(JdbcTemplate jdbcTemplate, FeedbackService feedbackService) {
        this.jdbcTemplate = jdbcTemplate;
        this.feedbackService = feedbackService;
    }

    @GetMapping("/summary")
    public EmailSummary summary(@AuthenticationPrincipal AuthenticatedUser principal) {
        return jdbcTemplate.queryForObject("""
                SELECT COUNT(*) AS total,
                       COUNT(*) FILTER (WHERE delivery.delivery_status = 'SENT') AS sent,
                       COUNT(*) FILTER (WHERE delivery.delivery_status = 'FAILED') AS failed,
                       COUNT(*) FILTER (WHERE delivery.delivery_status = 'PENDING') AS pending,
                       COUNT(*) FILTER (WHERE delivery.delivery_status = 'RETRYING') AS retrying
                FROM email_delivery_attempts delivery
                JOIN feedback_requests request ON request.id = delivery.feedback_request_id
                WHERE request.organization_id = ?
                """, (row, rowNumber) -> new EmailSummary(row.getLong("total"), row.getLong("sent"),
                row.getLong("failed"), row.getLong("pending"), row.getLong("retrying")),
                principal.getOrganizationId());
    }

    @GetMapping("/deliveries")
    public List<EmailDeliveryView> deliveries(@AuthenticationPrincipal AuthenticatedUser principal,
                                             @RequestParam(defaultValue = "100") int limit) {
        if (limit < 1 || limit > 200) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "limit must be between 1 and 200");
        }
        UUID organizationId = principal.getOrganizationId();
        return jdbcTemplate.query("""
                SELECT delivery.id, release.release_id, app_user.stakeholder_type,
                       delivery.recipient_email, delivery.subject, delivery.delivery_status,
                       delivery.attempt_number, delivery.created_at, delivery.sent_at
                FROM email_delivery_attempts delivery
                JOIN feedback_requests request ON request.id = delivery.feedback_request_id
                JOIN release_records release ON release.id = request.release_record_id
                JOIN users app_user ON app_user.id = request.stakeholder_user_id
                WHERE request.organization_id = ?
                ORDER BY delivery.created_at DESC
                LIMIT ?
                """, (row, rowNumber) -> {
            Timestamp sentAt = row.getTimestamp("sent_at");
            return new EmailDeliveryView(row.getObject("id", UUID.class), row.getString("release_id"),
                    row.getString("stakeholder_type"), maskEmail(row.getString("recipient_email")),
                    row.getString("subject"), row.getString("delivery_status"),
                    row.getInt("attempt_number"), row.getTimestamp("created_at").toInstant(),
                    sentAt == null ? null : sentAt.toInstant());
        }, organizationId, limit);
    }

    @GetMapping("/preview")
    public EmailPreview preview(@AuthenticationPrincipal AuthenticatedUser principal,
                                @RequestParam String releaseId,
                                @RequestParam UUID stakeholderUserId) {
        return feedbackService.previewEmail(principal.getOrganizationId(), releaseId, stakeholderUserId);
    }

    private static String maskEmail(String email) {
        int at = email == null ? -1 : email.indexOf('@');
        if (at <= 0) return "[redacted]";
        return email.substring(0, 1) + "***" + email.substring(at);
    }

    public record EmailSummary(long total, long sent, long failed, long pending, long retrying) { }

    public record EmailDeliveryView(UUID id, String releaseId, String stakeholderType,
                                    String recipientHint, String subject, String deliveryStatus,
                                    int attemptNumber, Instant createdAt, Instant sentAt) { }
}
