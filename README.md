# Numou Sharia

Numou Sharia provides reusable Sharia knowledge, policy, governance and assurance capabilities for the Numou ecosystem. It is optional and contextual: business execution and financial effects remain with their owning capabilities.

## Current implementation

M1 domain foundation:
- stable knowledge-source identity and provenance metadata;
- immutable source editions, exact-version citations and integrity-aware evidence references;
- attributed scholarly opinions with explicit publication state and relationships;
- versioned standards, exact-version clauses and source provenance;
- typed policy rules, pinned references and approval-gated immutable policy lifecycle;
- tenant/organization-scoped Sharia profile versions with explicit policy-version bindings and exclusions;
- deterministic applicability decisions retaining profile/policy versions, evaluation time, context snapshot and reason codes;
- application orchestration with trusted scope resolution, exact-version repositories, append-only decision/audit ports, transaction boundary and idempotency contract.

The current implementation is a framework-neutral domain slice. Application ports, persistence, trusted tenant-context resolution, authorization, board/review workflow and runtime adapters remain subsequent slices.

## Modules

- `numou-sharia-domain`: core domain types and invariants.

## Ownership boundaries

- `numou-sharia` owns Sharia knowledge provenance, scholarly opinion, standards, policy profiles, applicability, review/governance and assurance contracts.
- `numou-syirkah` owns Sharia-specific partnership agreement execution and partner allocation.
- Finance/Accounting owns journals, posting and financial statements.
- Contract owns binding agreement lifecycle; other domain capabilities own their operational execution.
- Numou Foundation remains the owner of neutral shared primitives. This repository must not create competing Money, Party, tenant or actor abstractions.

## Architecture

See [AGENTS.md](AGENTS.md), [M1 Domain Model](docs/architecture/M1-DOMAIN-MODEL.md), [M1.2 Policy Lifecycle](docs/architecture/M1-2-STANDARDS-POLICY-LIFECYCLE.md) and [M1.3 Profiles and Applicability](docs/architecture/M1-3-PROFILES-APPLICABILITY.md). Every published module must be added to the Numou capability catalog before release.

## Build

Requires the canonical Numou shared Maven parent and configured Maven repository access. Run `mvn -B -ntp verify` from the repository root.
