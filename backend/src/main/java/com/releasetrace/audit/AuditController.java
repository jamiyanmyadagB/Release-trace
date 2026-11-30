package com.releasetrace.audit;

import com.releasetrace.identity.AuthenticatedUser;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;

@RestController
@RequestMapping("/api/v1/audit")
public class AuditController {
    private static final String AUDIT_QUERY = """
            SELECT event_type, release_id, details, occurred_at
            FROM (
                SELECT 'RELEASE_RECORDED' AS event_type, release.release_id,
                       'Release recorded for ' || release.repository_name AS details,
                       release.created_at AS occurred_at
                FROM release_records release
                WHERE release.organization_id = ?
                UNION ALL
                SELECT 'EVIDENCE_RECORDED', release.release_id,
                       'Evidence ' || evidence.evidence_type || ' version ' || evidence.evidence_version,
                       evidence.collected_at
                FROM evidence_records evidence
                JOIN release_records release ON release.id = evidence.release_record_id
                WHERE release.organization_id = ?
                UNION ALL
                SELECT 'FEEDBACK_REQUESTED', release.release_id,
                       'Feedback request ' || request.status, request.created_at
                FROM feedback_requests request
                JOIN release_records release ON release.id = request.release_record_id
                WHERE request.organization_id = ?
                UNION ALL
                SELECT 'FEEDBACK_RECEIVED', release.release_id,
                       'Feedback response received (' || request.rating || '/5)', request.answered_at
                FROM feedback_requests request
                JOIN release_records release ON release.id = request.release_record_id
                WHERE request.organization_id = ? AND request.status = 'ANSWERED'
                UNION ALL
                SELECT 'EMAIL_DELIVERY', release.release_id,
                       'Email delivery ' || delivery.delivery_status || ' (' || app_user.stakeholder_type || ')',
                       delivery.created_at
                FROM email_delivery_attempts delivery
                JOIN feedback_requests request ON request.id = delivery.feedback_request_id
                JOIN release_records release ON release.id = request.release_record_id
                JOIN users app_user ON app_user.id = request.stakeholder_user_id
                WHERE request.organization_id = ?
            ) events
            ORDER BY occurred_at DESC
            LIMIT ?
            """;

    private final JdbcTemplate jdbcTemplate;

    public AuditController(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @GetMapping("/events")
    @PreAuthorize("hasRole('ADMIN')")
    public List<AuditEvent> events(@AuthenticationPrincipal AuthenticatedUser principal,
                                   @RequestParam(defaultValue = "50") int limit) {
        if (limit < 1 || limit > 200) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "limit must be between 1 and 200");
        }
        UUID organizationId = principal.getOrganizationId();
        return jdbcTemplate.query(AUDIT_QUERY, (row, rowNumber) -> new AuditEvent(
                row.getString("event_type"), row.getString("release_id"), row.getString("details"),
                row.getTimestamp("occurred_at").toInstant()),
                organizationId, organizationId, organizationId, organizationId, organizationId, limit);
    }

    public record AuditEvent(String eventType, String releaseId, String details, Instant occurredAt) { }
}
