# M1.10 — Policy Draft Revision Foundation

## Scope

This slice establishes the durable draft-content foundation before review and publication commands are exposed.

- Draft content is represented by immutable, append-only revisions.
- Each revision carries the complete PolicyVersion draft snapshot, revision number, timestamp and trusted actor reference.
- Optimistic revision sequencing prevents a stale editor from silently overwriting a newer draft.
- Authorization is delegated to the host-owned Numou authorization port.
- Tenant scope comes only from trusted execution context; tenant and actor are never accepted as command fields.
- Idempotency, draft append and audit evidence share the existing Sharia unit of work.
- PostgreSQL storage has tenant RLS and append-only mutation protection.

## Boundaries

Draft revisions are separate from sharia_policy_version, which remains the immutable published-snapshot store. This slice does not yet submit a draft for review, record reviewer decisions, approve or publish a policy. Those transitions require explicit workflow events and approval evidence bound to the exact revision ID and content digest. No published policy is mutated.
