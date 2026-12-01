package com.releasetrace.audit;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuditService {

    private final JdbcTemplate jdbcTemplate;

    public AuditService(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Transactional
    public void record(UUID organizationId, UUID actorUserId, String action,
                       String entityType, String entityId, String metadata) {
        jdbcTemplate.update("""
                INSERT INTO audit_events
                    (id, organization_id, actor_user_id, action, entity_type, entity_id, metadata, created_at)
                VALUES (?, ?, CAST(? AS uuid), ?, ?, ?, ?, ?)
                """, UUID.randomUUID(), organizationId,
                actorUserId == null ? null : actorUserId.toString(),
                action, entityType, entityId,
                metadata == null || metadata.length() <= 500 ? metadata : metadata.substring(0, 500),
                java.sql.Timestamp.from(Instant.now()));
    }

    @Transactional(readOnly = true)
    public List<AuditEntry> recent(UUID organizationId) {
        return jdbcTemplate.query("""
                SELECT id, actor_user_id, action, entity_type, entity_id, metadata, created_at
                FROM audit_events
                WHERE organization_id = ?
                ORDER BY created_at DESC
                LIMIT 100
                """, (result, row) -> new AuditEntry(
                        result.getObject("id", UUID.class),
                        result.getObject("actor_user_id", UUID.class),
                        result.getString("action"),
                        result.getString("entity_type"),
                        result.getString("entity_id"),
                        result.getString("metadata"),
                        result.getTimestamp("created_at").toInstant()), organizationId);
    }

    public record AuditEntry(UUID id, UUID actorUserId, String action, String entityType,
                             String entityId, String metadata, Instant createdAt) { }
}