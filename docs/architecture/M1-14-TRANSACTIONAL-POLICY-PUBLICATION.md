# M1.14 — Transactional policy approval and publication

## Scope

M1.14 verifies the application workflow against the real PostgreSQL persistence adapters. It does not introduce another transaction manager, event bus, authorization system, or governance policy.

## Approval transaction

The application handler performs the following work inside one tenant-bound ShariaUnitOfWork transaction:

1. Resolve trusted tenant and owner scope from the host context.
2. Obtain the host authorization grant for the exact draft revision.
3. Reserve/check the administrative idempotency key.
4. Load the exact immutable draft revision and verify it is still the latest revision for the policy.
5. Ask the host governance port whether the revision is eligible for formal approval.
6. Append formal approval evidence pinned to the revision and content digest.
7. Append the audit record and complete idempotency in the same transaction.

## Publication transaction

1. Resolve trusted scope and host authorization.
2. Reserve/check the publication idempotency key.
3. Load the exact draft revision and its formal approval evidence.
4. Recompute and compare the content digest; reject missing or mismatched approval.
5. Apply the domain lifecycle transitions and append the immutable PUBLISHED snapshot.
6. Append the publication audit record and complete idempotency in the same transaction.

The database's unique policy-version identity prevents a second publication of the same version under a different idempotency key. A failed audit or persistence operation rolls back the snapshot and idempotency reservation.

## Verification

The PostgreSQL Testcontainers integration suite invokes the real ApprovePolicyDraftHandler and PublishApprovedPolicyHandler with JDBC-backed draft, approval, policy-version, audit, and idempotency adapters. It verifies:

- successful approval and publication;
- same-key replay without duplicate approval, publication, or audit;
- duplicate publication under a different key is rejected;
- publication audit failure rolls back the policy snapshot and idempotency reservation;
- the stored policy is PUBLISHED and retains its independently configured effective date.

The integration suite uses a non-superuser, non-BYPASSRLS application role. CI is the authoritative verification environment; this change does not claim a local test run.

## Governance boundary

Quorum, reviewer eligibility, independence, authority and separation-of-duties remain host-governed. A reviewer recommendation is not formal approval. The framework records evidence and enforces workflow boundaries; it does not issue automated fiqh rulings.

## Known follow-up

The current draft digest implementation is based on the Java record string representation. Before a stable external digest contract or long-lived cross-version interoperability is promised, introduce a versioned canonical serialization format and migration/verification strategy. Do not silently change digest semantics for already recorded approvals.
