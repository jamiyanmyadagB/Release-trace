CREATE TABLE release_records (
    id UUID PRIMARY KEY,
    release_id VARCHAR(16) NOT NULL,
    organization_id UUID NOT NULL REFERENCES organizations(id) ON DELETE CASCADE,
    provider VARCHAR(64) NOT NULL,
    repository_name VARCHAR(255) NOT NULL,
    commit_sha VARCHAR(64) NOT NULL,
    pipeline_id VARCHAR(128) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT release_records_release_id_key UNIQUE (release_id),
    CONSTRAINT release_records_idempotency_key
        UNIQUE (organization_id, provider, repository_name, commit_sha, pipeline_id)
);

CREATE INDEX release_records_org_created_at_idx
    ON release_records (organization_id, created_at DESC);
