-- Draft content is append-only and separate from immutable published policy snapshots.
CREATE TABLE sharia_policy_draft_revision (
    tenant_id UUID NOT NULL,
    owner_scope_kind VARCHAR(24) NOT NULL CHECK (owner_scope_kind IN ('TENANT', 'ORGANIZATION')),
    owner_scope_ref VARCHAR(240) NOT NULL,
    revision_id UUID NOT NULL,
    policy_id UUID NOT NULL,
    policy_version_id UUID NOT NULL,
    revision_number INTEGER NOT NULL CHECK (revision_number > 0),
    domain_scope VARCHAR(240) NOT NULL,
    recorded_at TIMESTAMPTZ NOT NULL,
    recorded_by VARCHAR(240) NOT NULL,
    snapshot JSONB NOT NULL,
    PRIMARY KEY (tenant_id, revision_id),
    UNIQUE (tenant_id, owner_scope_kind, owner_scope_ref, policy_id, revision_number),
    UNIQUE (tenant_id, policy_version_id)
);
CREATE INDEX ix_sharia_policy_draft_latest
    ON sharia_policy_draft_revision (tenant_id, owner_scope_kind, owner_scope_ref, policy_id, revision_number DESC);
CREATE TRIGGER trg_sharia_policy_draft_revision_immutable
    BEFORE UPDATE OR DELETE ON sharia_policy_draft_revision
    FOR EACH ROW EXECUTE FUNCTION sharia_reject_mutation();
ALTER TABLE sharia_policy_draft_revision ENABLE ROW LEVEL SECURITY;
CREATE POLICY sharia_policy_draft_revision_tenant_isolation ON sharia_policy_draft_revision
    USING (tenant_id = NULLIF(current_setting('app.tenant_id', true), '')::uuid)
    WITH CHECK (tenant_id = NULLIF(current_setting('app.tenant_id', true), '')::uuid);
