-- Tenant-scoped audit trail for workspace activity.
CREATE TABLE IF NOT EXISTS audit_events (
    id              UUID PRIMARY KEY,
    organization_id UUID NOT NULL REFERENCES organizations(id) ON DELETE CASCADE,
    actor_user_id   UUID REFERENCES users(id) ON DELETE SET NULL,
    action          VARCHAR(64) NOT NULL,
    entity_type     VARCHAR(48) NOT NULL,
    entity_id       VARCHAR(128),
    metadata        VARCHAR(500),
    created_at      TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS audit_events_org_created_idx
    ON audit_events (organization_id, created_at DESC);