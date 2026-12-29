-- Sharia persistence baseline. All rows are tenant-bound; owner_scope additionally
-- distinguishes tenant-wide from organization-owned records within that tenant.
CREATE TABLE sharia_profile_version (
    tenant_id UUID NOT NULL,
    owner_scope_kind VARCHAR(24) NOT NULL CHECK (owner_scope_kind IN ('TENANT', 'ORGANIZATION')),
    owner_scope_ref VARCHAR(240) NOT NULL,
    profile_version_id VARCHAR(160) NOT NULL,
    profile_id VARCHAR(160) NOT NULL,
    version_number INTEGER NOT NULL CHECK (version_number > 0),
    status VARCHAR(24) NOT NULL CHECK (status IN ('DRAFT', 'PUBLISHED', 'WITHDRAWN')),
    jurisdiction VARCHAR(120) NOT NULL,
    effective_from TIMESTAMPTZ NOT NULL,
    effective_until TIMESTAMPTZ,
    published_at TIMESTAMPTZ,
    withdrawn_at TIMESTAMPTZ,
    snapshot JSONB NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (tenant_id, profile_version_id),
    UNIQUE (tenant_id, owner_scope_kind, owner_scope_ref, profile_id, version_number),
    CHECK (effective_until IS NULL OR effective_until > effective_from),
    CHECK ((status = 'DRAFT' AND published_at IS NULL AND withdrawn_at IS NULL)
        OR (status = 'PUBLISHED' AND published_at IS NOT NULL AND withdrawn_at IS NULL)
        OR (status = 'WITHDRAWN' AND published_at IS NOT NULL AND withdrawn_at >= published_at))
);

CREATE INDEX ix_sharia_profile_effective
    ON sharia_profile_version (tenant_id, owner_scope_kind, owner_scope_ref, jurisdiction, effective_from);

CREATE TABLE sharia_applicability_decision (
    tenant_id UUID NOT NULL,
    decision_id VARCHAR(160) NOT NULL,
    owner_scope_kind VARCHAR(24) NOT NULL CHECK (owner_scope_kind IN ('TENANT', 'ORGANIZATION')),
    owner_scope_ref VARCHAR(240) NOT NULL,
    status VARCHAR(40) NOT NULL,
    profile_version_id VARCHAR(160),
    policy_version_refs JSONB NOT NULL,
    context_snapshot JSONB NOT NULL,
    reason_codes JSONB NOT NULL,
    human_review_required BOOLEAN NOT NULL,
    decided_at TIMESTAMPTZ NOT NULL,
    PRIMARY KEY (tenant_id, decision_id),
    FOREIGN KEY (tenant_id, profile_version_id)
        REFERENCES sharia_profile_version (tenant_id, profile_version_id)
);

CREATE INDEX ix_sharia_decision_owner_time
    ON sharia_applicability_decision (tenant_id, owner_scope_kind, owner_scope_ref, decided_at DESC);

CREATE TABLE sharia_audit_record (
    tenant_id UUID NOT NULL,
    audit_id UUID NOT NULL DEFAULT gen_random_uuid(),
    owner_scope_kind VARCHAR(24) NOT NULL CHECK (owner_scope_kind IN ('TENANT', 'ORGANIZATION')),
    owner_scope_ref VARCHAR(240) NOT NULL,
    action VARCHAR(160) NOT NULL,
    subject_id VARCHAR(240) NOT NULL,
    occurred_at TIMESTAMPTZ NOT NULL,
    attributes JSONB NOT NULL DEFAULT '{}'::jsonb,
    PRIMARY KEY (tenant_id, audit_id)
);

CREATE INDEX ix_sharia_audit_subject_time
    ON sharia_audit_record (tenant_id, subject_id, occurred_at DESC);

CREATE TABLE sharia_idempotency (
    tenant_id UUID NOT NULL,
    owner_scope_kind VARCHAR(24) NOT NULL CHECK (owner_scope_kind IN ('TENANT', 'ORGANIZATION')),
    owner_scope_ref VARCHAR(240) NOT NULL,
    idempotency_key VARCHAR(240) NOT NULL,
    request_fingerprint CHAR(64) NOT NULL,
    state VARCHAR(16) NOT NULL CHECK (state IN ('PROCESSING', 'COMPLETED')),
    decision_id VARCHAR(160),
    result_snapshot JSONB,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    completed_at TIMESTAMPTZ,
    PRIMARY KEY (tenant_id, owner_scope_kind, owner_scope_ref, idempotency_key),
    FOREIGN KEY (tenant_id, decision_id)
        REFERENCES sharia_applicability_decision (tenant_id, decision_id),
    CHECK ((state = 'PROCESSING' AND completed_at IS NULL)
        OR (state = 'COMPLETED' AND completed_at IS NOT NULL AND result_snapshot IS NOT NULL))
);

-- Immutable evidence: corrections are represented by new versions/records.
CREATE OR REPLACE FUNCTION sharia_reject_mutation() RETURNS trigger AS $$
BEGIN
    RAISE EXCEPTION 'Sharia evidence records are append-only';
END;
$$ LANGUAGE plpgsql;

CREATE TRIGGER trg_sharia_profile_version_immutable
    BEFORE UPDATE OR DELETE ON sharia_profile_version
    FOR EACH ROW EXECUTE FUNCTION sharia_reject_mutation();
CREATE TRIGGER trg_sharia_decision_immutable
    BEFORE UPDATE OR DELETE ON sharia_applicability_decision
    FOR EACH ROW EXECUTE FUNCTION sharia_reject_mutation();
CREATE TRIGGER trg_sharia_audit_immutable
    BEFORE UPDATE OR DELETE ON sharia_audit_record
    FOR EACH ROW EXECUTE FUNCTION sharia_reject_mutation();

-- Reuse Numou's established transaction-local tenant context convention.
ALTER TABLE sharia_profile_version ENABLE ROW LEVEL SECURITY;
ALTER TABLE sharia_applicability_decision ENABLE ROW LEVEL SECURITY;
ALTER TABLE sharia_audit_record ENABLE ROW LEVEL SECURITY;
ALTER TABLE sharia_idempotency ENABLE ROW LEVEL SECURITY;

CREATE POLICY sharia_profile_tenant_isolation ON sharia_profile_version
    USING (tenant_id = NULLIF(current_setting('app.tenant_id', true), '')::uuid)
    WITH CHECK (tenant_id = NULLIF(current_setting('app.tenant_id', true), '')::uuid);
CREATE POLICY sharia_decision_tenant_isolation ON sharia_applicability_decision
    USING (tenant_id = NULLIF(current_setting('app.tenant_id', true), '')::uuid)
    WITH CHECK (tenant_id = NULLIF(current_setting('app.tenant_id', true), '')::uuid);
CREATE POLICY sharia_audit_tenant_isolation ON sharia_audit_record
    USING (tenant_id = NULLIF(current_setting('app.tenant_id', true), '')::uuid)
    WITH CHECK (tenant_id = NULLIF(current_setting('app.tenant_id', true), '')::uuid);
CREATE POLICY sharia_idempotency_tenant_isolation ON sharia_idempotency
    USING (tenant_id = NULLIF(current_setting('app.tenant_id', true), '')::uuid)
    WITH CHECK (tenant_id = NULLIF(current_setting('app.tenant_id', true), '')::uuid);
