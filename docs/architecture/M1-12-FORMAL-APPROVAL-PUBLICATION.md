# M1.12 — Formal policy approval and publication

## Purpose

M1.12 separates reviewer recommendations from the formal approval decision and the subsequent publication of an immutable policy version.

## Approval boundary

- The command accepts only an idempotency key and exact draft revision ID. Tenant, actor and authority are resolved through trusted host ports.
- Approval is allowed only for the latest immutable draft revision.
- The approval workflow pins the revision ID and SHA-256 digest of its policy snapshot.
- A host-owned `ShariaPolicyApprovalGovernancePort` evaluates configured quorum, reviewer outcomes, separation of duties and authority requirements. This repository does not impose a universal board composition or quorum.
- The authorization grant supplies the approver and authority/resolution references.
- Approval evidence is append-only and audited in the same unit of work.

## Publication boundary

- Publication requires a formal approval record for the exact revision.
- The draft digest is recomputed and compared before publication.
- Publication creates a new immutable `PolicyVersion` using the domain `submitForReview → approve → publish` transitions and appends it through the existing `ShariaPolicyVersionStore`.
- `effectiveFrom` remains a policy-effective date; `publishedAt` is the actual publication instant.
- Publication is authorized, idempotent and audited. The policy version store's unique identity constraints remain the final duplicate-publication guard.

## Persistence status and next slice

This milestone adds domain/application contracts and handlers. The PostgreSQL implementation of `PolicyApprovalWorkflowStore`, schema constraints for one formal approval per revision, and adapter-level integration tests are deliberately the next persistence slice. Until that adapter exists, deployments must not claim durable formal approval or publication support merely by wiring in-memory ports.

Lifecycle events must use the canonical Numou shared outbox when integrated; this milestone does not introduce another event bus.

## Safety and governance

An `ACCEPTED` review recommendation is not formal approval. Human scholarly governance remains responsible for jurisprudential judgment. Automated eligibility checks may enforce configured workflow conditions but must not infer Sharia rulings or authenticity.
