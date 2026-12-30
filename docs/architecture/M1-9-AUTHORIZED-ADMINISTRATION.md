# M1.9 — Authorized Sharia Administration Commands

## Scope

M1.9 adds an application-owned authorization boundary and transactional command orchestration for the published-version terminal lifecycle operations:

- Withdraw a published policy version.
- Supersede a published policy version with an exact, separately published successor.
- Withdraw a published profile version for an explicitly selected jurisdiction.

Draft creation, review submission, approval and publication remain a separate administration workflow milestone. They require draft/review persistence and must not be simulated by mutating published snapshot rows.

## Authorization

`ShariaAdministrationAuthorizationPort` is a host-owned port. The host implementation resolves the authenticated actor, checks the relevant permission in the current tenant/owner scope and returns an authorization grant with actor, authority and decision/resolution references.

Commands never accept tenant identity, actor identity or authority identity. Resource IDs supplied by callers are not authorization. The application handler obtains the execution scope from `TrustedShariaScopePort` and calls authorization before opening the write transaction.

The permission vocabulary is explicit and operation-specific. This module does not implement its own user directory, role store, policy engine or identity provider. A Numou host adapter must bind this port to the canonical authorization capability available in its deployment.

## Atomic execution

After authorization, the handler opens the existing tenant-bound Sharia unit of work. Within that transaction it:

1. Reserves the administrative idempotency key and checks the canonical SHA-256 request fingerprint.
2. Confirms the target version is currently published and active at the command instant.
3. For supersession, confirms the exact successor version is also published and active.
4. Appends the immutable lifecycle event.
5. Appends audit evidence with actor, authority and decision references.
6. Completes the idempotency reservation.

All database effects share the same JDBC transaction and RLS tenant context. A failure rolls back both the reservation and lifecycle/audit writes. Replays with the same key and fingerprint do not repeat the operation; key reuse with a different fingerprint is rejected. A unique terminal-event index also prevents a second terminal lifecycle decision for the same version under a different idempotency key.

## Persistence

Migration `V4__sharia_administration_idempotency.sql` adds a tenant-RLS protected idempotency table. The lifecycle event tables remain append-only. No published snapshot or prior applicability decision is updated.

## Deliberately deferred

- Draft policy/profile creation and editing.
- Submit-for-review, approval and publication command handlers.
- Board composition, quorum, appointment and meeting workflows.
- HTTP/API resource layer and host-specific authorization adapter.
- Outbox publication; when lifecycle domain events are integrated, use Numou's shared outbox/event envelope rather than adding another event bus.

These operations need explicit draft/review persistence and deployment-level authorization wiring before they can be exposed safely.
