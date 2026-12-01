-- Feedback requests and email delivery attempts.
-- Idempotent so it is safe on databases where these tables already exist.

CREATE TABLE IF NOT EXISTS feedback_requests (
    id                  UUID PRIMARY KEY,
    release_record_id   UUID NOT NULL REFERENCES release_records(id) ON DELETE CASCADE,
    organization_id     UUID NOT NULL REFERENCES organizations(id) ON DELETE CASCADE,
    stakeholder_user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    token_hash          VARCHAR(64) NOT NULL UNIQUE,
    status              VARCHAR(16) NOT NULL DEFAULT 'PENDING',
    expires_at          TIMESTAMPTZ NOT NULL,
    created_at          TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    answered_at         TIMESTAMPTZ,
    rating              INTEGER,
    category            VARCHAR(32),
    comment             VARCHAR(1000),
    CONSTRAINT feedback_requests_status_check
        CHECK (status IN ('PENDING', 'SENT', 'ANSWERED', 'EXPIRED')),
    CONSTRAINT feedback_requests_token_hash_check
        CHECK (token_hash ~ '^[0-9a-f]{64}$'),
    CONSTRAINT feedback_requests_rating_check
        CHECK (rating >= 1 AND rating <= 5),
    CONSTRAINT feedback_requests_category_check
        CHECK (category IN ('QUALITY', 'COMMUNICATION', 'DELIVERY_SPEED', 'OTHER')),
    CONSTRAINT feedback_requests_answer_state_check
        CHECK ((status = 'ANSWERED' AND rating IS NOT NULL AND category IS NOT NULL AND answered_at IS NOT NULL)
            OR (status <> 'ANSWERED' AND rating IS NULL AND category IS NULL AND answered_at IS NULL))
);

CREATE INDEX IF NOT EXISTS feedback_requests_org_created_idx
    ON feedback_requests (organization_id, created_at DESC);
CREATE INDEX IF NOT EXISTS feedback_requests_release_idx
    ON feedback_requests (organization_id, release_record_id, created_at DESC);
CREATE INDEX IF NOT EXISTS feedback_requests_stakeholder_idx
    ON feedback_requests (stakeholder_user_id, status, expires_at);

CREATE TABLE IF NOT EXISTS email_delivery_attempts (
    id                  UUID PRIMARY KEY,
    feedback_request_id UUID NOT NULL REFERENCES feedback_requests(id) ON DELETE CASCADE,
    recipient_email     VARCHAR(320) NOT NULL,
    subject             VARCHAR(255) NOT NULL,
    delivery_status     VARCHAR(16) NOT NULL,
    attempt_number      INTEGER NOT NULL,
    error_summary       VARCHAR(240),
    created_at          TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    sent_at             TIMESTAMPTZ,
    CONSTRAINT email_delivery_attempts_attempt_number_check CHECK (attempt_number > 0),
    CONSTRAINT email_delivery_attempts_delivery_status_check
        CHECK (delivery_status IN ('PENDING', 'SENT', 'FAILED', 'RETRYING')),
    CONSTRAINT email_delivery_attempts_request_number_key
        UNIQUE (feedback_request_id, attempt_number)
);

CREATE INDEX IF NOT EXISTS email_delivery_attempts_status_created_idx
    ON email_delivery_attempts (delivery_status, created_at DESC);