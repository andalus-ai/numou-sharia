# M1.15 — Versioned canonical policy digest

## Purpose

Approval and review evidence must bind to the complete immutable policy snapshot without depending on Java record formatting, runtime implementation details, or incidental `toString()` behavior.

## Canonical format

New evidence uses `numou-sharia-policy-draft:v1` and SHA-256 over a deterministic binary encoding:

- UTF-8 strings are length-prefixed by their byte length.
- Integers, booleans, epoch seconds and nanoseconds use fixed-width binary encodings.
- Optional values have explicit presence markers.
- Lists have explicit element counts; authored order is preserved.
- Every field is encoded in an explicit, documented order.
- The digest covers policy/version identity, descriptive content, all rules and conditions, standard/opinion/source references, citation locators and notes, lifecycle state, approval metadata, effective/publication dates and terminal lifecycle metadata.

The output remains a lowercase 64-character SHA-256 hex value to preserve existing persistence contracts. The format identifier is part of the hashed preimage.

## Backward compatibility

Before M1.15, review submissions and formal approvals stored SHA-256 of Java `PolicyVersion.toString()`. Existing records are not rewritten.

Verification accepts either:
1. the new canonical v1 digest; or
2. the legacy pre-M1.15 digest, recomputed only for compatibility verification.

All new submissions and approvals write canonical v1 digests. This dual-verification approach preserves existing evidence without a destructive data migration or weakening the exact-snapshot comparison. A future format must add a new versioned encoder and verifier; never reinterpret v1 or remove legacy verification until an explicit retention/migration policy permits it.

## Tests

Unit tests cover repeatability, digest shape, policy statement changes, rule ordering, citation locator changes, and legacy digest acceptance. Existing PostgreSQL workflow tests continue to exercise exact-revision approval and publication.

## Security and governance

A digest proves content identity, not scholarly authenticity, authority, or Sharia compliance. Authorization, reviewer independence, quorum, approval authority and decision meaning remain governed by the host organization and qualified reviewers.
