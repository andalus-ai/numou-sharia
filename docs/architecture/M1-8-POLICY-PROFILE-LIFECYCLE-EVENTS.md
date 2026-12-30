# M1.8 — Policy and Profile Lifecycle Events

## Decision

Published policy and profile snapshots are immutable evidence. Withdrawal and supersession are later governance decisions and must not update the original snapshot row or replace a previously recorded applicability decision.

M1.8 introduces append-only lifecycle event streams for those later decisions. Applicability reads now resolve a policy/profile at an explicit `asOf` instant by combining its immutable published snapshot with lifecycle events whose `occurred_at` is at or before that instant.

## Event model

- Policy lifecycle events: `WITHDRAWN`, `SUPERSEDED`.
- Profile lifecycle events: `WITHDRAWN`.
- Every event is tenant- and owner-scope-bound, carries an authority reference, a decision/resolution reference and an occurrence instant.
- A supersession event must identify the exact successor policy version. A version cannot supersede itself.
- Events are append-only, protected by PostgreSQL RLS and mutation-rejection triggers.
- Duplicate or conflicting lifecycle facts are rejected by database identity/constraints rather than silently overwriting history.

## Effective-time semantics

For a policy/profile published at time P and lifecycle event at time E:

- An evaluation at T where P <= T < E may use the version.
- An evaluation at T where T >= E must not use the version.
- A historical evaluation before E remains reproducible after E is recorded.
- Future-dated lifecycle events do not affect earlier evaluations.
- The original JSON snapshot and earlier decision rows remain unchanged.

Policy repository reads require an explicit `asOf` instant. Profile lookup already accepted one; it now excludes versions withdrawn by a lifecycle event as of that instant. Only `PUBLISHED` snapshots are eligible for new evaluations.

## Transaction and security boundaries

Lifecycle writes use the same opaque `ShariaTransaction` capability and tenant-bound unit of work as other Sharia persistence. The adapter validates that the transaction is active and bound to the exact trusted tenant/owner scope. Commands must obtain scope from trusted server-side context; tenant identity must never be accepted from a client payload.

The event table records authority and resolution references, not a local scholarly approval workflow. A production command/API must additionally delegate authorization to the canonical Numou authorization capability; this repository must not create a competing authorization engine. That command/API integration, idempotent administrative request orchestration, and outbox publication remain follow-up work.

## Migration and verification

Flyway migration `V3__sharia_lifecycle_events.sql` adds both event tables, tenant RLS, append-only triggers, lookup indexes and references to the immutable snapshots. PostgreSQL integration coverage verifies historical-versus-current resolution for both policy and profile withdrawal.

## Deliberately not included

- Editing or deleting a published snapshot.
- Rewriting old applicability decisions.
- Automatically choosing scholarly positions or issuing a Sharia ruling.
- A new authorization framework, event bus or outbox.
- Full board meeting, quorum, appointment and approval workflow.
