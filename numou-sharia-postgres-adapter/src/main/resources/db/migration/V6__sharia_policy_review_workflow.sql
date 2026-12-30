-- Review submissions and reviewer recommendations are immutable and bound to exact draft revision content.
CREATE TABLE sharia_policy_review_submission (
    tenant_id UUID NOT NULL,
    owner_scope_kind VARCHAR(24) NOT NULL CHECK (owner_scope_kind IN ('TENANT', 'ORGANIZATION')),
    owner_scope_ref VARCHAR(240) NOT NULL,
    submission_id UUID NOT NULL,
    revision_id UUID NOT NULL,
    content_digest CHAR(64) NOT NULL CHECK (content_digest ~ '^[0-9a-f]{64}$'),
    submitted_at TIMESTAMPTZ NOT NULL,
    submitted_by VARCHAR(240) NOT NULL,
    PRIMARY KEY (tenant_id, submission_id),
    UNIQUE (tenant_id, revision_id),
    FOREIGN KEY (tenant_id, revision_id)
        REFERENCES sharia_policy_draft_revision (tenant_id, revision_id)
);
CREATE INDEX ix_sharia_review_submission_revision
    ON sharia_policy_review_submission (tenant_id, owner_scope_kind, owner_scope_ref, revision_id);
CREATE TRIGGER trg_sharia_policy_review_submission_immutable
    BEFORE UPDATE OR DELETE ON sharia_policy_review_submission
    FOR EACH ROW EXECUTE FUNCTION sharia_reject_mutation();
ALTER TABLE sharia_policy_review_submission ENABLE ROW LEVEL SECURITY;
CREATE POLICY sharia_policy_review_submission_tenant_isolation ON sharia_policy_review_submission
    USING (tenant_id = NULLIF(current_setting('app.tenant_id', true), '')::uuid)
    WITH CHECK (tenant_id = NULLIF(current_setting('app.tenant_id', true), '')::uuid);

CREATE TABLE sharia_policy_review_decision (
    tenant_id UUID NOT NULL,
    owner_scope_kind VARCHAR(24) NOT NULL CHECK (owner_scope_kind IN ('TENANT', 'ORGANIZATION')),
    owner_scope_ref VARCHAR(240) NOT NULL,
    decision_id UUID NOT NULL,
    submission_id UUID NOT NULL,
    revision_id UUID NOT NULL,
    content_digest CHAR(64) NOT NULL CHECK (content_digest ~ '^[0-9a-f]{64}$'),
    outcome VARCHAR(32) NOT NULL CHECK (outcome IN ('ACCEPTED', 'CHANGES_REQUESTED', 'REJECTED')),
    reviewer_reference VARCHAR(240) NOT NULL,
    authority_reference VARCHAR(240) NOT NULL,
    resolution_reference VARCHAR(240) NOT NULL,
    decided_at TIMESTAMPTZ NOT NULL,
    rationale TEXT NOT NULL CHECK (length(trim(rationale)) > 0),
    PRIMARY KEY (tenant_id, decision_id),
    UNIQUE (tenant_id, submission_id, reviewer_reference),
    FOREIGN KEY (tenant_id, submission_id)
        REFERENCES sharia_policy_review_submission (tenant_id, submission_id)
);
CREATE INDEX ix_sharia_policy_review_decision_submission
    ON sharia_policy_review_decision (tenant_id, owner_scope_kind, owner_scope_ref, submission_id, decided_at);
CREATE TRIGGER trg_sharia_policy_review_decision_immutable
    BEFORE UPDATE OR DELETE ON sharia_policy_review_decision
    FOR EACH ROW EXECUTE FUNCTION sharia_reject_mutation();
ALTER TABLE sharia_policy_review_decision ENABLE ROW LEVEL SECURITY;
CREATE POLICY sharia_policy_review_decision_tenant_isolation ON sharia_policy_review_decision
    USING (tenant_id = NULLIF(current_setting('app.tenant_id', true), '')::uuid)
    WITH CHECK (tenant_id = NULLIF(current_setting('app.tenant_id', true), '')::uuid);
