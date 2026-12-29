# M1.6 — Trusted tenant execution scope and atomic idempotency

## Purpose

Make the tenant security boundary and transaction semantics explicit before implementing PostgreSQL repositories.

## Execution scope

`ShariaExecutionScope` contains two separate trusted values:

- `TenantId`: the authenticated Numou platform tenant, reused from `numou-foundation`.
- `ProfileScope`: the Sharia owner scope (tenant-wide or organization-owned) used by Sharia domain applicability.

Neither value is accepted from `EvaluateApplicabilityCommand`. The trusted scope adapter resolves both from authenticated server-side context. Organization references must never be parsed or coerced into tenant IDs.

Every repository and idempotency port receives the complete execution scope. PostgreSQL adapters must set `app.tenant_id` from `TenantId` using transaction-local configuration and must include owner scope predicates where appropriate. RLS does not replace application authorization.

## Transaction and idempotency ordering

The application now executes:

1. Resolve trusted `ShariaExecutionScope`.
2. Begin the tenant-bound `ShariaUnitOfWork`.
3. Reserve or replay the idempotency key using tenant + owner scope + key.
4. On a new reservation, resolve the profile and exact pinned policy versions.
5. Append the immutable applicability decision.
6. Append the audit record.
7. Complete the idempotency record with the decision snapshot.
8. Commit the single transaction.

A matching completed key replays its stored result without re-running evaluation. A mismatched fingerprint fails. A failure at any point rolls back the reservation, decision, audit and completion together. The adapter must serialize concurrent requests for the same idempotency key using a database uniqueness/locking strategy; a committed `PROCESSING` row is not an acceptable steady state.

## Shared Numou integration

- Reuse `tech.kayys.numou.foundation.domain.tenant.TenantId`; do not introduce a Sharia tenant identifier.
- Preserve the existing `app.tenant_id` transaction-local PostgreSQL RLS convention.
- Keep Sharia owner scope distinct from authenticated tenant identity.
- The adapter should bridge its reactive transaction implementation without relying on pooled-thread `ThreadLocal` state.
- Do not add a second event bus or outbox. Future Sharia events must use Numou's existing transactional outbox.

## Scope of this milestone

This change establishes the application contract and tests the orchestration order. It does not claim concrete PostgreSQL repository wiring or PostgreSQL integration-test coverage. Those remain the next milestone, including RLS cross-tenant denial, append-only enforcement, concurrent idempotency, rollback and runtime-role verification.
