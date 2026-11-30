CREATE TABLE feedback_requests (
    id UUID PRIMARY KEY,
    release_record_id UUID NOT NULL REFERENCES release_records(id) ON DELETE CASCADE,
    organization_id UUID NOT NULL REFERENCES organizations(id) ON DELETE CASCADE,
    stakeholder_user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    token_hash VARCHAR(64) NOT NULL UNIQUE CHECK (token_hash ~ '^[0-9a-f]{64}$'),
    status VARCHAR(16) NOT NULL DEFAULT 'PENDING'
        CHECK (status IN ('PENDING', 'SENT', 'ANSWERED', 'EXPIRED')),
    expires_at TIMESTAMPTZ NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    answered_at TIMESTAMPTZ,
    rating INTEGER CHECK (rating BETWEEN 1 AND 5),
    category VARCHAR(32) CHECK (category IN ('QUALITY', 'COMMUNICATION', 'DELIVERY_SPEED', 'OTHER')),
    comment VARCHAR(1000),
    CONSTRAINT feedback_requests_answer_state_check CHECK (
        (status = 'ANSWERED' AND rating IS NOT NULL AND category IS NOT NULL AND answered_at IS NOT NULL)
        OR (status <> 'ANSWERED' AND rating IS NULL AND category IS NULL AND answered_at IS NULL)
    )
);

CREATE INDEX feedback_requests_org_created_idx
    ON feedback_requests (organization_id, created_at DESC);
CREATE INDEX feedback_requests_release_idx
    ON feedback_requests (organization_id, release_record_id, created_at DESC);
CREATE INDEX feedback_requests_stakeholder_idx
    ON feedback_requests (stakeholder_user_id, status, expires_at);

CREATE TABLE email_delivery_attempts (
    id UUID PRIMARY KEY,
    feedback_request_id UUID NOT NULL REFERENCES feedback_requests(id) ON DELETE CASCADE,
    recipient_email VARCHAR(320) NOT NULL,
    subject VARCHAR(255) NOT NULL,
    delivery_status VARCHAR(16) NOT NULL
        CHECK (delivery_status IN ('PENDING', 'SENT', 'FAILED', 'RETRYING')),
    attempt_number INTEGER NOT NULL CHECK (attempt_number > 0),
    error_summary VARCHAR(240),
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    sent_at TIMESTAMPTZ,
    CONSTRAINT email_delivery_attempts_request_number_key UNIQUE (feedback_request_id, attempt_number)
);

CREATE INDEX email_delivery_attempts_status_created_idx
    ON email_delivery_attempts (delivery_status, created_at DESC);
