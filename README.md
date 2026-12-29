# Numou Sharia

Numou Sharia provides reusable Sharia knowledge, policy, governance and assurance capabilities for the Numou ecosystem. It is optional and contextual: business execution and financial effects remain with their owning capabilities.

## Current implementation

M1 initial domain slice:
- stable knowledge-source identity and provenance metadata;
- immutable source edition metadata, including language and original/translation distinction;
- exact-version source citations and integrity-aware evidence references;
- attributed scholarly opinions with explicit publication state;
- explicit support, qualification, disagreement and supersession relationships;
- versioned standards, exact-version clauses and source provenance;
- typed policy rules with pinned standard clauses and scholarly opinions;
- approval-gated policy publication, effective dates, withdrawal and explicit supersession.

The current domain artifact is framework-neutral. Sharia profiles, applicability, assessment, board/review workflow, persistence adapters and runtime integration remain subsequent slices.

## Modules

- `numou-sharia-domain`: core domain types and invariants.

## Ownership boundaries

- `numou-sharia` owns Sharia knowledge provenance, scholarly opinion, standards, policy profiles, applicability, review/governance and assurance contracts.
- `numou-syirkah` owns Sharia-specific partnership agreement execution and partner allocation.
- Finance/Accounting owns journals, posting and financial statements.
- Contract owns binding agreement lifecycle; other domain capabilities own their operational execution.
- Numou Foundation remains the owner of neutral shared primitives. This repository must not create competing Money, Party, tenant or actor abstractions.

## Architecture

See [AGENTS.md](AGENTS.md) and [M1 Domain Model](docs/architecture/M1-DOMAIN-MODEL.md). Every published module must be added to the Numou capability catalog before release.

## Build

Requires the canonical Numou shared Maven parent and configured Maven repository access. Run `mvn -B -ntp verify` from the repository root.
