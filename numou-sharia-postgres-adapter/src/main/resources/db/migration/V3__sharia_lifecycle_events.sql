-- Later lifecycle decisions are facts, not updates to published immutable snapshots.
CREATE TABLE sharia_policy_lifecycle_event (
    tenant_id UUID NOT NULL,
    owner_scope_kind VARCHAR(24) NOT NULL CHECK (owner_scope_kind IN ('TENANT', 'ORGANIZATION')),
    owner_scope_ref VARCHAR(240) NOT NULL,
    event_id UUID NOT NULL DEFAULT gen_random_uuid(),
    policy_version_id UUID NOT NULL,
    event_type VARCHAR(24) NOT NULL CHECK (event_type IN ('SUPERSEDED', 'WITHDRAWN')),
    occurred_at TIMESTAMPTZ NOT NULL,
    authority_reference VARCHAR(240) NOT NULL,
    decision_reference VARCHAR(240) NOT NULL,
    successor_policy_version_id UUID,
    PRIMARY KEY (tenant_id, event_id),
    FOREIGN KEY (tenant_id, policy_version_id) REFERENCES sharia_policy_version (tenant_id, policy_version_id),
    CHECK ((event_type = 'SUPERSEDED' AND successor_policy_version_id IS NOT NULL
                AND successor_policy_version_id <> policy_version_id)
        OR (event_type = 'WITHDRAWN' AND successor_policy_version_id IS NULL))
);
CREATE INDEX ix_sharia_policy_lifecycle_asof
    ON sharia_policy_lifecycle_event (tenant_id, owner_scope_kind, owner_scope_ref, policy_version_id, occurred_at);
CREATE TABLE sharia_profile_lifecycle_event (
    tenant_id UUID NOT NULL,
    owner_scope_kind VARCHAR(24) NOT NULL CHECK (owner_scope_kind IN ('TENANT', 'ORGANIZATION')),
    owner_scope_ref VARCHAR(240) NOT NULL,
    event_id UUID NOT NULL DEFAULT gen_random_uuid(),
    profile_version_id VARCHAR(160) NOT NULL,
    event_type VARCHAR(24) NOT NULL CHECK (event_type IN ('WITHDRAWN')),
    occurred_at TIMESTAMPTZ NOT NULL,
    authority_reference VARCHAR(240) NOT NULL,
    decision_reference VARCHAR(240) NOT NULL,
    PRIMARY KEY (tenant_id, event_id),
    FOREIGN KEY (tenant_id, profile_version_id) REFERENCES sharia_profile_version (tenant_id, profile_version_id)
);
CREATE UNIQUE INDEX ux_sharia_policy_single_terminal_event
    ON sharia_policy_lifecycle_event (tenant_id, owner_scope_kind, owner_scope_ref, policy_version_id);
CREATE INDEX ix_sharia_profile_lifecycle_asof
    ON sharia_profile_lifecycle_event (tenant_id, owner_scope_kind, owner_scope_ref, profile_version_id, occurred_at);

CREATE UNIQUE INDEX ux_sharia_profile_single_terminal_event
    ON sharia_profile_lifecycle_event (tenant_id, owner_scope_kind, owner_scope_ref, profile_version_id);

CREATE TRIGGER trg_sharia_policy_lifecycle_immutable
    BEFORE UPDATE OR DELETE ON sharia_policy_lifecycle_event
    FOR EACH ROW EXECUTE FUNCTION sharia_reject_mutation();
CREATE TRIGGER trg_sharia_profile_lifecycle_immutable
    BEFORE UPDATE OR DELETE ON sharia_profile_lifecycle_event
    FOR EACH ROW EXECUTE FUNCTION sharia_reject_mutation();

ALTER TABLE sharia_policy_lifecycle_event ENABLE ROW LEVEL SECURITY;
ALTER TABLE sharia_profile_lifecycle_event ENABLE ROW LEVEL SECURITY;
CREATE POLICY sharia_policy_lifecycle_tenant_isolation ON sharia_policy_lifecycle_event
    USING (tenant_id = NULLIF(current_setting('app.tenant_id', true), '')::uuid)
    WITH CHECK (tenant_id = NULLIF(current_setting('app.tenant_id', true), '')::uuid);
CREATE POLICY sharia_profile_lifecycle_tenant_isolation ON sharia_profile_lifecycle_event
    USING (tenant_id = NULLIF(current_setting('app.tenant_id', true), '')::uuid)
    WITH CHECK (tenant_id = NULLIF(current_setting('app.tenant_id', true), '')::uuid);
