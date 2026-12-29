# Numou Sharia Contributor Guidelines

These rules complement the Numou Core contributor guidelines at https://github.com/andalus-ai/numu/blob/main/AGENTS.md.

## Required reading
Before changing code, consult the Numou capability catalog and domain capability matrix, this repository's architecture decisions, the owning capability's public contracts, and the shared Numou parent/Foundation contracts. Every published module must be registered in the Numou capability catalog. Keep this file concise; detailed design belongs in docs.

## Ownership
- Numou Sharia owns reusable Sharia knowledge provenance, scholarly opinion attribution, standards, versioned policy profiles, applicability, review/governance and assurance contracts.
- Domain execution remains with its owner: Syirkah in numou-syirkah, journal posting in Finance/Accounting, commercial execution in Commerce, and binding agreements in Contract.
- Do not create a second identity registry, workflow engine, accounting engine, contract engine or generic document store.
- Sharia policy is opt-in and contextual. Neutral Numou capabilities must not acquire a mandatory dependency on this repository.

## Domain invariants
- Distinguish source identity, immutable source editions, citations and derived scholarly opinions.
- Preserve original-language and translated editions as distinct, linked records.
- Opinions are attributed to a scholar or institution, carry methodology/context and evidence references, and may coexist or differ.
- Never silently collapse scholarly disagreement into one universal answer.
- Published standards and policy versions are immutable; corrections create new versions and explicit supersession links.
- Every assessment or decision pins exact policy/standard/opinion versions and its evidence set.
- Automated checks may evaluate explicit conditions; they must not present themselves as qualified jurisprudential rulings.
- Tenant scope and authorization come from trusted server-side context, not caller-supplied identifiers.

## Engineering
- Keep domain code framework-neutral and deterministic.
- Reuse shared Foundation primitives when their contracts fit; do not introduce competing Money, Party, tenant or actor types.
- Keep dependencies acyclic: domain inward, application over domain, adapters outward.
- Use explicit lifecycle states, effective times, provenance, stable identifiers and versioned public contracts.
- Add tests for validation, immutability, version pinning, attribution and tenant boundaries at the appropriate layer.
- Run narrow module tests and the full Maven reactor when available. Report unrun tests and dependency-resolution failures honestly.

## Changes and migrations
- Prefer one coherent milestone over speculative module proliferation.
- Inspect consumers before changing public types or artifact coordinates.
- Do not remove legacy sources or alter production data without an accepted migration and rollback plan.
- Do not merge pull requests or make destructive changes without explicit authorization.
