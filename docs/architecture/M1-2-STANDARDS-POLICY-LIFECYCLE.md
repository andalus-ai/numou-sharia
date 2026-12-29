# M1.2 — Standards and Versioned Policy Lifecycle

## Standards
A `StandardDocument` is the stable identity of an issuing body's standard family. Each `StandardVersion` is an immutable published edition with jurisdiction, publication/effective dates, provenance citations and an optional explicit predecessor. `StandardClause` identifies a clause within one exact standard version. A later edition never mutates a prior edition.

## Policies
`PolicyId` identifies a policy across versions. `PolicyVersionId` identifies one immutable policy snapshot. Each snapshot pins exact `StandardVersionId`, `StandardClauseId` and `OpinionId` references plus source citations. Rules are typed as required, prohibited, conditional, evidence-required or exception; conditional rules must state their conditions.

## Lifecycle
`DRAFT → IN_REVIEW → APPROVED → PUBLISHED → SUPERSEDED` with withdrawal allowed only from the published state. Approval is represented by an authority reference, decision/resolution reference and timestamp. Publication requires approval. Supersession records the successor version and timestamp; withdrawal records its timestamp. Both return new immutable states and do not alter the original published instance.

The current domain object is immutable: transitions return new values and the previous value remains unchanged. Persistence must append lifecycle events/version snapshots transactionally. Authorization, quorum and approver eligibility are application/governance concerns, not inferred from a string reference in the domain model.

## Temporal semantics
`effectiveFrom` and optional `effectiveUntil` describe policy applicability time, distinct from approval and publication instants. The caller must not apply a policy before its effective start or after its effective end. Historical assessments must pin exact policy version IDs and must not be recomputed using current policy.

## Ownership and limitations
Numou Sharia stores policy/standard definitions and decision provenance. Domain modules execute their own rules and effects. This slice does not resolve conflicting standards, determine which policy applies to a tenant, interpret jurisprudence, or automatically certify a business arrangement as Sharia-compliant.
