package com.releasetrace.dashboard;

import com.releasetrace.identity.AuthenticatedUser;
import java.math.BigDecimal;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/dashboard")
public class DashboardController {
    private final JdbcTemplate jdbcTemplate;

    public DashboardController(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @GetMapping("/summary")
    public DashboardSummary summary(@AuthenticationPrincipal AuthenticatedUser principal) {
        UUID organizationId = principal.getOrganizationId();
        BigDecimal averageRating = jdbcTemplate.queryForObject("""
                SELECT AVG(rating)
                FROM feedback_requests
                WHERE organization_id = ? AND status = 'ANSWERED'
                """, BigDecimal.class, organizationId);
        return new DashboardSummary(
                count("SELECT COUNT(*) FROM release_records WHERE organization_id = ?", organizationId),
                count("""
                        SELECT COUNT(*)
                        FROM evidence_records evidence
                        JOIN release_records release ON release.id = evidence.release_record_id
                        WHERE release.organization_id = ?
                        """, organizationId),
                count("""
                        SELECT COUNT(*)
                        FROM email_delivery_attempts delivery
                        JOIN feedback_requests request ON request.id = delivery.feedback_request_id
                        WHERE request.organization_id = ?
                        """, organizationId),
                count("""
                        SELECT COUNT(*)
                        FROM email_delivery_attempts delivery
                        JOIN feedback_requests request ON request.id = delivery.feedback_request_id
                        WHERE request.organization_id = ? AND delivery.delivery_status = 'SENT'
                        """, organizationId),
                count("""
                        SELECT COUNT(*)
                        FROM email_delivery_attempts delivery
                        JOIN feedback_requests request ON request.id = delivery.feedback_request_id
                        WHERE request.organization_id = ? AND delivery.delivery_status = 'FAILED'
                        """, organizationId),
                averageRating,
                count("""
                        SELECT COUNT(*)
                        FROM feedback_requests
                        WHERE organization_id = ? AND status = 'ANSWERED'
                        """, organizationId));
    }

    private long count(String sql, UUID organizationId) {
        Long value = jdbcTemplate.queryForObject(sql, Long.class, organizationId);
        return value == null ? 0L : value;
    }

    public record DashboardSummary(long releaseCount, long evidenceCount,
                                   long emailDeliveryAttempts, long emailsSent,
                                   long emailsFailed, BigDecimal averageFeedbackRating,
                                   long feedbackResponseCount) { }
}
