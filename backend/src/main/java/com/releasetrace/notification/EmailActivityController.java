package com.releasetrace.notification;

import com.releasetrace.identity.AuthenticatedUser;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/admin/emails")
public class EmailActivityController {

    private final JdbcTemplate jdbcTemplate;

    public EmailActivityController(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @GetMapping
    @PreAuthorize("hasRole('ADMIN')")
    public List<EmailAttempt> recent(@AuthenticationPrincipal AuthenticatedUser principal) {
        return jdbcTemplate.query("""
                SELECT a.id, a.recipient_email, a.subject, a.delivery_status, a.attempt_number,
                       a.error_summary, a.created_at, a.sent_at, rr.release_id
                FROM email_delivery_attempts a
                JOIN feedback_requests fr ON fr.id = a.feedback_request_id
                JOIN release_records rr ON rr.id = fr.release_record_id
                WHERE fr.organization_id = ?
                ORDER BY a.created_at DESC
                LIMIT 100
                """, (result, row) -> new EmailAttempt(
                        result.getObject("id", UUID.class),
                        result.getString("recipient_email"),
                        result.getString("subject"),
                        result.getString("delivery_status"),
                        result.getInt("attempt_number"),
                        result.getString("error_summary"),
                        result.getTimestamp("created_at").toInstant(),
                        result.getTimestamp("sent_at") == null ? null : result.getTimestamp("sent_at").toInstant(),
                        result.getString("release_id")), principal.getOrganizationId());
    }

    public record EmailAttempt(UUID id, String recipient, String subject, String deliveryStatus,
                               int attemptNumber, String errorSummary, Instant createdAt,
                               Instant sentAt, String releaseId) { }
}