# M1.4 — Application and Persistence Boundary

## Scope
M1.4 adds application orchestration ports for applicability evaluation. It intentionally does not add a database-specific adapter: the repository has not yet selected/verified a Sharia persistence schema or adapter convention, and the shared Numou persistence/outbox infrastructure should be integrated rather than duplicated.

## Use-case flow
1. Resolve tenant/organization scope from trusted server-side execution context.
2. Resolve the profile version effective at the injected clock instant.
3. Fetch only the exact policy version IDs pinned by that profile, scoped to the same owner.
4. Evaluate with the deterministic domain evaluator.
5. Append the decision and audit record inside one unit of work.
6. Execute through a durable idempotency port keyed by owner scope and caller request key.

## Ports
- `TrustedShariaScopePort`: trusted tenant/organization context; commands never accept owner IDs.
- `ShariaProfileVersionRepository`: effective profile lookup scoped by owner.
- `ShariaPolicyVersionRepository`: exact pinned policy lookup scoped by owner.
- `ApplicabilityDecisionRepository`: append-only decision history.
- `ShariaAuditPort`: append-only audit record.
- `ShariaUnitOfWork`: transaction boundary joining decision, audit and any outbox append.
- `ApplicabilityIdempotencyPort`: durable idempotency with request-fingerprint conflict detection.

## Consistency and security requirements for adapters
- PostgreSQL implementations should use the existing Numou tenant transaction/RLS pattern and join the same transaction for decision, audit and outbox writes.
- Tenant scope must be derived from authenticated execution context and validated again at each repository boundary.
- Decision IDs and idempotency records must be unique within owner scope. A reused idempotency key with a different request fingerprint must fail rather than replay an unrelated result.
- Decision history is append-only. Policy/profile records are immutable published snapshots; updates create new versions.
- Outbox events, if emitted, must use the shared Numou outbox/event envelope. Do not add a second event table or event bus.
- The application layer uses an injected `Clock`; no wall-clock calls are hidden inside domain evaluation.

## Deferred
A concrete persistence adapter, schema/migrations, RLS policy DDL, API transport, event publication contract and integration tests against PostgreSQL are intentionally deferred until the repository's database profile and deployment conventions are confirmed. This is a deliberate separation, not a claim that persistence is complete.
