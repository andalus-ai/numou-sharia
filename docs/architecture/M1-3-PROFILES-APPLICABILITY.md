# M1.3 — Sharia Profiles and Policy Applicability

## Purpose and boundary
A Sharia profile selects an explicitly pinned set of policy versions for a tenant or organization and contextual business activity. Applicability answers only which policies are in scope. It does not assess compliance, interpret jurisprudence, rank opinions or issue a Sharia ruling.

## Model
- `ShariaProfile` is the stable profile identity and owner scope.
- `ShariaProfileVersion` is an immutable version snapshot with jurisdiction, effective interval, policy bindings and explicit exclusions.
- Each `ProfilePolicyBinding` pins one exact `PolicyVersionId` and declares domain scopes plus optional activity and jurisdiction constraints. Empty activity/jurisdiction sets are deliberate wildcards; missing context is not treated as a wildcard when a binding requires that dimension.
- `ProfileScope` references the owning tenant or organization through an opaque external reference. It is not a competing Numou tenant identity type.
- `PolicyApplicabilityContext` is a decision-time snapshot. The application adapter must construct its scope from trusted server-side tenant/organization context, never from an untrusted request field.

## Outcomes
- `APPLICABLE`: one or more exact pinned, published and effective policy versions match.
- `NOT_APPLICABLE`: no profile binding covers the requested domain scope.
- `INSUFFICIENT_CONTEXT`: a required domain/activity/jurisdiction dimension is absent.
- `NO_POLICY_FOUND`: a binding matches but no pinned policy version is available and effective at the decision time.
- `PROFILE_UNAVAILABLE`: no profile is resolved or its version is outside its effective/withdrawal interval.
- `SCOPE_MISMATCH`: the profile belongs to a different tenant/organization scope.

Every decision retains the exact profile version, policy version IDs, evaluation time, context snapshot and reason codes. It is therefore explainable and can be persisted as an immutable historical record. A later profile/policy change does not rewrite an earlier decision.

## Temporal behavior
Profile and policy effective intervals are half-open: `effectiveFrom <= evaluatedAt < effectiveUntil`. Publication and withdrawal/supersession instants are also checked. Historical evaluation may select a policy that was later superseded or withdrawn, provided the requested evaluation instant precedes that lifecycle event and lies within its effective interval.

## Security and implementation boundary
The domain evaluator is deterministic and has no tenant resolver, repository, clock, database, authorization engine or external dependency. The application layer must resolve the profile and exact pinned policy versions, enforce authorization, validate trusted scope, and persist the decision/audit event transactionally. Missing pinned policy records are reported as `NO_POLICY_FOUND`, not silently substituted with a newer version.
