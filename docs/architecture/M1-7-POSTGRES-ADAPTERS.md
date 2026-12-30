# M1.7 — PostgreSQL persistence adapters

## Scope

This milestone makes the M1.4–M1.6 application ports operational against PostgreSQL. It includes immutable profile/policy snapshot writes, exact-scope reads, append-only applicability/audit writes, durable idempotency and a tenant-bound JDBC unit of work.

## Transaction capability

The application layer defines an opaque `ShariaTransaction` marker. `ShariaUnitOfWork` supplies that capability to the use case, and every repository/idempotency operation receives it explicitly. Adapters reject tokens not created by the PostgreSQL unit of work, tokens that are already closed, and tokens whose bound tenant/owner scope differs from the scope passed to a repository.

The JDBC implementation:
- obtains one connection and disables auto-commit;
- sets `app.tenant_id` with PostgreSQL `set_config(..., true)` before invoking the use case;
- serializes every JDBC operation, commit, rollback and close on one dedicated virtual-thread executor;
- completes the returned stage only after commit/rollback and connection close;
- never stores transaction state in a `ThreadLocal`, never exposes the connection to application code, and does not allow concurrent JDBC operations on one connection.

The executor is transaction-scoped rather than shared so asynchronous `CompletionStage` continuations can safely submit sequential operations without relying on callback thread affinity. All SQL operations remain serialized.

## Persistence

### Profile versions

`JdbcShariaProfileVersionStore` appends a complete immutable JSONB snapshot and its indexed identity/lifecycle columns. `JdbcShariaProfileVersionRepository` resolves an effective published profile using tenant, owner scope, jurisdiction and evaluation instant. It fails closed if more than one effective profile matches the same selection criteria rather than choosing arbitrarily.

### Policy versions

Migration V2 adds `sharia_policy_version`, with tenant/owner scope, exact policy-version identity, lifecycle lookup columns and immutable JSONB snapshot. Store and repository adapters append snapshots and load only the exact requested IDs within the trusted tenant and owner scope.

### Decisions and audit

Applicability decisions and audit records are appended in the same database transaction. The database triggers reject updates/deletes to profile versions, policy versions, decisions and audit evidence. Corrections must be represented by new version/evidence records.

### Idempotency

The adapter inserts a `PROCESSING` reservation under the unique key (tenant, owner-scope kind, owner-scope reference, idempotency key), then locks and reads it:
- matching `COMPLETED` rows replay their stored decision snapshot;
- a fingerprint mismatch raises `IdempotencyConflictException`;
- a newly inserted reservation runs the operation and changes to `COMPLETED` with its result snapshot;
- an existing committed `PROCESSING` row is treated as an invariant violation.

The unique constraint serializes concurrent attempts. Reservation, decision, audit and completion all participate in the outer unit of work. Failure rolls the entire transaction back, so a normal committed `PROCESSING` row cannot remain.

## Tenant isolation

Every Sharia table has row-level security based on transaction-local `app.tenant_id`. Queries also constrain owner scope; RLS is not treated as a substitute for owner-scope authorization. Integration tests connect as a non-owner, non-superuser, non-`BYPASSRLS` application role so tests exercise actual RLS rather than PostgreSQL owner bypass.

The adapter does not infer a tenant from an organization reference. `TenantId` comes from trusted server-side context and remains distinct from `ProfileScope`.

## Verification

The PostgreSQL Testcontainers suite exercises:
- migration execution against PostgreSQL 16;
- immutable profile/policy snapshot round trips;
- cross-tenant reads returning no rows under RLS;
- concurrent duplicate idempotency requests producing one decision and one audit record;
- same-key/different-fingerprint rejection;
- rollback of reservation and decision when audit append fails.

Run the full reactor with `mvn -B -ntp verify`. Maven Failsafe runs the `*IT` suite during `verify`.

## Deliberate boundaries / follow-up

- The application has no policy/profile administration use cases yet; the append-only store ports are available for those future commands.
- Profile selection is explicit by jurisdiction; if the caller omits jurisdiction and multiple profiles are effective for the same owner, the adapter rejects the ambiguous selection.
- The current policy snapshot store persists exact snapshots; policy board/review workflow, lifecycle-event history and publication command handling remain subsequent application milestones.
- Deployment must provision a non-owner runtime role with least-privilege grants. Runtime must not connect as the migration/schema owner or a superuser.
- Existing Numou outbox/event infrastructure remains the future event publication path; this adapter adds no parallel event bus.
