CREATE TABLE organizations (
    id UUID PRIMARY KEY,
    name VARCHAR(160) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE users (
    id UUID PRIMARY KEY,
    organization_id UUID NOT NULL REFERENCES organizations(id) ON DELETE CASCADE,
    full_name VARCHAR(160) NOT NULL,
    email VARCHAR(320) NOT NULL,
    password_hash VARCHAR(100) NOT NULL,
    rbac_role VARCHAR(24) NOT NULL CHECK (rbac_role IN ('ADMIN', 'DEVELOPER', 'SECURITY', 'CLIENT', 'VIEWER')),
    stakeholder_type VARCHAR(24) NOT NULL CHECK (stakeholder_type IN ('DEVELOPER', 'TESTER', 'SECURITY', 'CLIENT', 'EXECUTIVE', 'LEGAL')),
    notifications_enabled BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE UNIQUE INDEX users_email_lower_idx ON users (LOWER(email));
CREATE INDEX users_organization_id_idx ON users (organization_id);
