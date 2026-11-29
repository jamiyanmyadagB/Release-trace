package com.releasetrace.integration.github;

import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class WebhookEventRepository {
    private final JdbcTemplate jdbcTemplate;

    public WebhookEventRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public boolean insertIfAbsent(UUID id, String provider, String deliveryId, String eventType, byte[] payload) {
        return jdbcTemplate.update("""
                INSERT INTO webhook_events (id, provider, delivery_id, event_type, payload, processing_status)
                VALUES (?, ?, ?, ?, ?, 'RECEIVED')
                ON CONFLICT ON CONSTRAINT webhook_events_provider_delivery_id_key DO NOTHING
                """, id, provider, deliveryId, eventType, payload) == 1;
    }

    public void markQueued(UUID id) {
        int updated = jdbcTemplate.update("""
                UPDATE webhook_events
                SET processing_status = 'QUEUED'
                WHERE id = ? AND processing_status = 'RECEIVED'
                """, id);
        if (updated != 1) {
            throw new IllegalStateException("Webhook event was not in RECEIVED state");
        }
    }

    public void markProcessed(UUID id) {
        int updated = jdbcTemplate.update("""
                UPDATE webhook_events
                SET processing_status = 'PROCESSED', processed_at = CURRENT_TIMESTAMP, error_summary = NULL
                WHERE id = ? AND processing_status = 'QUEUED'
                """, id);
        if (updated == 0) {
            String status = jdbcTemplate.queryForObject(
                    "SELECT processing_status FROM webhook_events WHERE id = ?", String.class, id);
            if (!"PROCESSED".equals(status)) {
                throw new IllegalStateException("Webhook event is not queued for processing");
            }
        }
    }

    public void markDeadLettered(UUID id, String errorSummary) {
        String safeSummary = errorSummary == null ? "Processing failed" : errorSummary;
        if (safeSummary.length() > 500) {
            safeSummary = safeSummary.substring(0, 500);
        }
        jdbcTemplate.update("""
                UPDATE webhook_events
                SET processing_status = 'DEAD_LETTERED', error_summary = ?
                WHERE id = ? AND processing_status <> 'PROCESSED'
                """, safeSummary, id);
    }
}
