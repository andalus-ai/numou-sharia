# Numou Sharia

Numou Sharia provides reusable Sharia knowledge, policy, governance and assurance capabilities for the Numou ecosystem. It is optional and contextual: business execution and financial effects remain with their owning capabilities.

## Current implementation

- Framework-neutral domain foundation for source provenance, scholarly opinions, standards, immutable policy versions, Sharia profiles and deterministic policy applicability.
- Application use case with trusted tenant/owner scope, exact-version repositories, append-only decision/audit ports and explicit transaction capability.
- PostgreSQL adapters for profile and policy snapshots, append-only lifecycle events, applicability decisions, audit evidence and durable idempotency.
- Authorized, idempotent policy withdrawal/supersession and profile withdrawal command handlers with host-owned authorization.
- Flyway schema with tenant RLS, immutable evidence triggers, immutable policy-version snapshots and effective-time lifecycle-event resolution.
- PostgreSQL Testcontainers integration tests for tenant isolation, snapshot round trips, concurrent duplicate requests, idempotency conflicts and rollback.
- End-to-end approval and publication handlers verified against JDBC-backed PostgreSQL adapters, including idempotent replay, duplicate-publication rejection and publication-audit rollback.

The JDBC adapter establishes `app.tenant_id` transaction-locally and passes an opaque transaction token explicitly through every persistence port. A dedicated serial virtual-thread executor owns each connection for the complete transaction; no ThreadLocal or connection is exposed to application code.

## Modules

- `numou-sharia-domain`: framework-neutral domain types and invariants.
- `numou-sharia-application`: use cases and persistence/security ports.
- `numou-sharia-postgres-adapter`: Flyway migrations and JDBC persistence adapters.

## Ownership boundaries

- `numou-sharia` owns Sharia knowledge provenance, scholarly opinion, standards, policy profiles, applicability, review/governance and assurance.
- `numou-syirkah` owns Sharia-specific partnership agreement execution and partner allocation.
- Finance/Accounting owns journals, posting and financial statements.
- Contract owns binding agreement lifecycle; other domain capabilities own their operational execution.
- Numou Foundation remains the owner of neutral shared primitives. This repository must not create competing Money, Party, tenant or actor abstractions.

## Administration progress

- M1.10: authorized, idempotent, append-only policy draft revisions with optimistic sequencing and PostgreSQL tenant RLS.
- M1.11: exact-revision review submissions and append-only reviewer recommendations, with digest binding, host-governed reviewer independence and PostgreSQL tenant RLS.
- M1.12: formal approval and publication application handlers, pinned to an exact draft revision and content digest; approval eligibility is delegated to host governance.
- M1.13: PostgreSQL formal approval evidence adapter with exact-revision FK, one-approval-per-revision constraint, tenant RLS, append-only trigger and Testcontainers coverage.
- M1.14: transactional approval-to-publication integration using the actual application handlers and PostgreSQL adapters; approval, immutable publication snapshot, audit and idempotency effects share their respective unit-of-work transaction.\n- M1.15: versioned canonical SHA-256 policy digest for new review/approval evidence, with dual verification for pre-M1.15 legacy digests and no destructive rewrite of historical records.

## Architecture

See [AGENTS.md](AGENTS.md), [M1 Domain Model](docs/architecture/M1-DOMAIN-MODEL.md), [M1.2 Policy Lifecycle](docs/architecture/M1-2-STANDARDS-POLICY-LIFECYCLE.md), [M1.3 Profiles and Applicability](docs/architecture/M1-3-PROFILES-APPLICABILITY.md), [M1.5 PostgreSQL baseline](docs/architecture/M1-5-POSTGRES-PERSISTENCE-BASELINE.md), [M1.6 trusted execution scope and atomic idempotency](docs/architecture/M1-6-TRUSTED-SCOPE-ATOMIC-IDEMPOTENCY.md) and [M1.7 PostgreSQL adapters](docs/architecture/M1-7-POSTGRES-ADAPTERS.md), [M1.8 lifecycle events](docs/architecture/M1-8-POLICY-PROFILE-LIFECYCLE-EVENTS.md) and [M1.9 authorized administration](docs/architecture/M1-9-AUTHORIZED-ADMINISTRATION.md). [M1.10 policy draft revisions](docs/architecture/M1-10-POLICY-DRAFT-REVISIONS.md), [M1.11 review workflow](docs/architecture/M1-11-POLICY-REVIEW-WORKFLOW.md), [M1.12 formal approval and publication](docs/architecture/M1-12-FORMAL-APPROVAL-PUBLICATION.md), [M1.14 transactional policy publication](docs/architecture/M1-14-TRANSACTIONAL-POLICY-PUBLICATION.md), [M1.15 versioned canonical policy digest](docs/architecture/M1-15-VERSIONED-POLICY-DIGEST.md). Every published module must be added to the Numou capability catalog before release.

## Build

Requires the canonical Numou shared Maven parent and configured Maven repository access. Run `mvn -B -ntp verify` from the repository root. PostgreSQL integration tests use Testcontainers and run through Maven Failsafe during `verify`.
