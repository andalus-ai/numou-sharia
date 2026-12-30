-- Formal approval is distinct from reviewer recommendations and pins the exact draft revision.
CREATE TABLE sharia_policy_formal_approval (
    tenant_id UUID NOT NULL,
    owner_scope_kind VARCHAR(24) NOT NULL CHECK (owner_scope_kind IN ('TENANT', 'ORGANIZATION')),
    owner_scope_ref VARCHAR(240) NOT NULL,
    approval_id UUID NOT NULL,
    revision_id UUID NOT NULL,
    content_digest CHAR(64) NOT NULL CHECK (content_digest ~ '^[0-9a-f]{64}$'),
    authority_reference VARCHAR(240) NOT NULL,
    decision_reference VARCHAR(240) NOT NULL,
    approver_reference VARCHAR(240) NOT NULL,
    approved_at TIMESTAMPTZ NOT NULL,
    recorded_at TIMESTAMPTZ NOT NULL,
    PRIMARY KEY (tenant_id, approval_id),
    UNIQUE (tenant_id, owner_scope_kind, owner_scope_ref, revision_id),
    FOREIGN KEY (tenant_id, revision_id)
        REFERENCES sharia_policy_draft_revision (tenant_id, revision_id),
    CHECK (approved_at = recorded_at)
);
CREATE INDEX ix_sharia_policy_formal_approval_revision
    ON sharia_policy_formal_approval (tenant_id, owner_scope_kind, owner_scope_ref, revision_id);
CREATE TRIGGER trg_sharia_policy_formal_approval_immutable
    BEFORE UPDATE OR DELETE ON sharia_policy_formal_approval
    FOR EACH ROW EXECUTE FUNCTION sharia_reject_mutation();
ALTER TABLE sharia_policy_formal_approval ENABLE ROW LEVEL SECURITY;
CREATE POLICY sharia_policy_formal_approval_tenant_isolation ON sharia_policy_formal_approval
    USING (tenant_id = NULLIF(current_setting('app.tenant_id', true), '')::uuid)
    WITH CHECK (tenant_id = NULLIF(current_setting('app.tenant_id', true), '')::uuid);
