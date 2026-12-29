# M1.5 — PostgreSQL persistence baseline

## Scope

This milestone introduces the PostgreSQL adapter artifact and its first Flyway migration. It establishes storage constraints and tenant isolation for profile-version snapshots, applicability decisions, audit evidence and idempotency records.

It does **not** claim that the application ports are fully wired to production repositories yet. That adapter wiring and PostgreSQL integration suite remain the next implementation slice.

## Numou compatibility

The schema follows the existing Numou PostgreSQL conventions:
- tenant identity is a UUID and is isolated with PostgreSQL RLS;
- the transaction-local tenant setting is `app.tenant_id`, matching Numou's existing tenant transaction convention;
- migrations use Flyway's `db/migration` layout;
- decision and audit evidence are append-only at the database boundary.

The adapter is deliberately separate from the framework-neutral domain and application artifacts.

## Ownership and tenant scope

Every persisted row carries `tenant_id`. `owner_scope_kind` and `owner_scope_ref` then distinguish tenant-owned from organization-owned records inside that tenant. The database tenant ID must come from authenticated server-side execution context and must never be accepted from an external command payload.

The current application `ProfileScope` represents owner scope, not the authenticated tenant boundary. Before repository adapters are wired, the trusted execution context must expose both values explicitly. Do not infer a tenant UUID from an organization reference.

## Persistence invariants

- Profile versions, decisions and audit records cannot be updated or deleted.
- Corrections and policy changes create new versioned records.
- Decision rows retain exact profile version references, policy version references, context snapshots and reason codes.
- Idempotency is unique per tenant + owner scope + key; a fingerprint mismatch must be rejected.
- Idempotency completion and decision append must occur in one transaction. A committed `PROCESSING` row is not a successful result and must be treated as an operational inconsistency requiring recovery.
- PostgreSQL RLS is defense in depth; application authorization remains mandatory.
- Production database roles must not own these tables or have BYPASSRLS. Migration ownership and runtime roles must be separate.

## Follow-up before production

1. Extend trusted scope context to carry authenticated tenant UUID and owner `ProfileScope` separately.
2. Implement profile-version, decision, audit and idempotency adapters using one transaction/connection boundary.
3. Ensure idempotency reservation, operation and completion are atomic, including concurrent duplicate requests and fingerprint mismatch.
4. Add PostgreSQL integration tests for RLS, cross-tenant denial, append-only triggers, uniqueness, rollback and concurrent idempotency.
5. Confirm the production role grants and Flyway migration execution model for the deployment profile.

No bespoke outbox is introduced. Domain event publication should be joined to Numou's existing transactional outbox through the approved shared adapter when Sharia events are added.
