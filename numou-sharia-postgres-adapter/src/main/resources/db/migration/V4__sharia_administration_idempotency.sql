CREATE TABLE sharia_admin_idempotency (
    tenant_id UUID NOT NULL,
    owner_scope_kind VARCHAR(24) NOT NULL CHECK (owner_scope_kind IN ('TENANT', 'ORGANIZATION')),
    owner_scope_ref VARCHAR(240) NOT NULL,
    idempotency_key VARCHAR(240) NOT NULL,
    request_fingerprint CHAR(64) NOT NULL CHECK (request_fingerprint ~ '^[0-9a-f]{64}$'),
    state VARCHAR(16) NOT NULL CHECK (state IN ('PROCESSING', 'COMPLETED')),
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    completed_at TIMESTAMPTZ,
    PRIMARY KEY (tenant_id, owner_scope_kind, owner_scope_ref, idempotency_key),
    CHECK ((state = 'PROCESSING' AND completed_at IS NULL)
        OR (state = 'COMPLETED' AND completed_at IS NOT NULL))
);
CREATE INDEX ix_sharia_admin_idempotency_created
    ON sharia_admin_idempotency (tenant_id, created_at);
ALTER TABLE sharia_admin_idempotency ENABLE ROW LEVEL SECURITY;
CREATE POLICY sharia_admin_idempotency_tenant_isolation ON sharia_admin_idempotency
    USING (tenant_id = NULLIF(current_setting('app.tenant_id', true), '')::uuid)
    WITH CHECK (tenant_id = NULLIF(current_setting('app.tenant_id', true), '')::uuid);
