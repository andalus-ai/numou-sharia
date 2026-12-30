-- Exact immutable policy snapshots are persisted independently from profile bindings.
CREATE TABLE sharia_policy_version (
    tenant_id UUID NOT NULL,
    owner_scope_kind VARCHAR(24) NOT NULL CHECK (owner_scope_kind IN ('TENANT', 'ORGANIZATION')),
    owner_scope_ref VARCHAR(240) NOT NULL,
    policy_version_id UUID NOT NULL,
    policy_id UUID NOT NULL,
    version_number INTEGER NOT NULL CHECK (version_number > 0),
    status VARCHAR(24) NOT NULL CHECK (status IN ('DRAFT', 'IN_REVIEW', 'APPROVED', 'PUBLISHED', 'SUPERSEDED', 'WITHDRAWN')),
    domain_scope VARCHAR(240) NOT NULL,
    effective_from TIMESTAMPTZ NOT NULL,
    effective_until TIMESTAMPTZ,
    published_at TIMESTAMPTZ,
    superseded_at TIMESTAMPTZ,
    withdrawn_at TIMESTAMPTZ,
    snapshot JSONB NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (tenant_id, policy_version_id),
    UNIQUE (tenant_id, owner_scope_kind, owner_scope_ref, policy_id, version_number),
    CHECK (effective_until IS NULL OR effective_until > effective_from)
);

CREATE INDEX ix_sharia_policy_lookup
    ON sharia_policy_version (tenant_id, owner_scope_kind, owner_scope_ref, policy_version_id);

CREATE TRIGGER trg_sharia_policy_version_immutable
    BEFORE UPDATE OR DELETE ON sharia_policy_version
    FOR EACH ROW EXECUTE FUNCTION sharia_reject_mutation();

ALTER TABLE sharia_policy_version ENABLE ROW LEVEL SECURITY;
CREATE POLICY sharia_policy_tenant_isolation ON sharia_policy_version
    USING (tenant_id = NULLIF(current_setting('app.tenant_id', true), '')::uuid)
    WITH CHECK (tenant_id = NULLIF(current_setting('app.tenant_id', true), '')::uuid);
