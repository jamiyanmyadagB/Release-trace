CREATE TABLE webhook_events (
    id UUID PRIMARY KEY,
    provider VARCHAR(32) NOT NULL,
    delivery_id VARCHAR(128) NOT NULL,
    event_type VARCHAR(64) NOT NULL,
    payload BYTEA NOT NULL,
    processing_status VARCHAR(24) NOT NULL DEFAULT 'RECEIVED',
    received_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    processed_at TIMESTAMPTZ,
    error_summary VARCHAR(500),
    CONSTRAINT webhook_events_provider_delivery_id_key UNIQUE (provider, delivery_id),
    CONSTRAINT webhook_events_status_check CHECK (
        processing_status IN ('RECEIVED', 'QUEUED', 'PROCESSED', 'DEAD_LETTERED')
    )
);

CREATE INDEX webhook_events_status_received_idx
    ON webhook_events (processing_status, received_at);
