CREATE TABLE evidence_records (
    id UUID PRIMARY KEY,
    release_record_id UUID NOT NULL REFERENCES release_records(id),
    evidence_type VARCHAR(32) NOT NULL,
    payload JSONB NOT NULL,
    checksum CHAR(64) NOT NULL,
    evidence_version INTEGER NOT NULL CHECK (evidence_version > 0),
    source VARCHAR(64) NOT NULL,
    source_identifier VARCHAR(255) NOT NULL,
    collected_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT evidence_records_type_check CHECK (
        evidence_type IN ('COMMIT', 'PULL_REQUEST', 'REVIEW', 'APPROVAL', 'TEST_RESULT',
                          'BUILD', 'PIPELINE', 'DEPLOYMENT', 'SECURITY_SCAN')
    ),
    CONSTRAINT evidence_records_checksum_check CHECK (checksum ~ '^[0-9a-f]{64}$'),
    CONSTRAINT evidence_records_version_key UNIQUE
        (release_record_id, evidence_type, source, source_identifier, evidence_version)
);

CREATE INDEX evidence_records_lookup_idx
    ON evidence_records (release_record_id, evidence_type, source, source_identifier, evidence_version DESC);

CREATE FUNCTION prevent_evidence_record_mutation() RETURNS trigger
LANGUAGE plpgsql AS $$
BEGIN
    RAISE EXCEPTION 'evidence_records is append-only';
END;
$$;

CREATE TRIGGER evidence_records_append_only
    BEFORE UPDATE OR DELETE ON evidence_records
    FOR EACH ROW EXECUTE FUNCTION prevent_evidence_record_mutation();
