# Numou Sharia

Numou Sharia provides reusable Sharia knowledge, policy, governance and assurance capabilities for the Numou ecosystem. It is optional and contextual: business execution and financial effects remain with their owning capabilities.

## Current implementation

- Framework-neutral domain foundation for source provenance, scholarly opinions, standards, immutable policy versions, Sharia profiles and deterministic policy applicability.
- Application ports for trusted execution scope, exact-version repositories, append-only decisions/audit, tenant-bound unit of work and durable idempotency.
- PostgreSQL adapter baseline with Flyway schema, tenant RLS and append-only evidence constraints.

The PostgreSQL repository implementations and live database integration suite are not yet complete. The current application contract now carries the authenticated Numou `TenantId` separately from the Sharia `ProfileScope`; idempotency reservation, decision/audit writes and idempotency completion are enclosed by one unit-of-work boundary.

## Modules

- `numou-sharia-domain`: framework-neutral domain types and invariants.
- `numou-sharia-application`: use cases and persistence/security ports.
- `numou-sharia-postgres-adapter`: PostgreSQL migration and, in subsequent milestones, concrete persistence adapters.

## Ownership boundaries

- `numou-sharia` owns Sharia knowledge provenance, scholarly opinion, standards, policy profiles, applicability, review/governance and assurance.
- `numou-syirkah` owns Sharia-specific partnership agreement execution and partner allocation.
- Finance/Accounting owns journals, posting and financial statements.
- Contract owns binding agreement lifecycle; other domain capabilities own their operational execution.
- Numou Foundation remains the owner of neutral shared primitives. This repository must not create competing Money, Party, tenant or actor abstractions.

## Architecture

See [AGENTS.md](AGENTS.md), [M1 Domain Model](docs/architecture/M1-DOMAIN-MODEL.md), [M1.2 Policy Lifecycle](docs/architecture/M1-2-STANDARDS-POLICY-LIFECYCLE.md), [M1.3 Profiles and Applicability](docs/architecture/M1-3-PROFILES-APPLICABILITY.md), [M1.5 PostgreSQL baseline](docs/architecture/M1-5-POSTGRES-PERSISTENCE-BASELINE.md) and [M1.6 trusted execution scope and atomic idempotency](docs/architecture/M1-6-TRUSTED-SCOPE-ATOMIC-IDEMPOTENCY.md). Every published module must be added to the Numou capability catalog before release.

## Build

Requires the canonical Numou shared Maven parent and configured Maven repository access. Run `mvn -B -ntp verify` from the repository root.
