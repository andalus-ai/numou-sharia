# M1.13 — PostgreSQL formal approval persistence

## Schema

V7 creates `sharia_policy_formal_approval` with:
- tenant and owner-scope columns;
- exact immutable draft revision ID and SHA-256 content digest;
- formal authority and resolution references;
- authenticated approver reference;
- approval and recorded timestamps;
- a foreign key to the exact tenant-owned draft revision;
- a unique constraint allowing at most one formal approval for a revision within an owner scope;
- tenant RLS and append-only mutation protection.

The approval is distinct from `sharia_policy_review_decision`: reviewer recommendations do not satisfy the formal approval table or its constraints.

## Adapter

`JdbcPolicyApprovalWorkflowStore` implements the application port using the active opaque transaction token. Reads and writes require the exact trusted tenant and owner scope. The adapter reconstructs the immutable domain approval from persisted evidence.

The approval insert, idempotency reservation/completion, audit append and eventual policy snapshot publication are expected to execute through the same `ShariaUnitOfWork` transaction. No connection or transaction implementation leaks to the application layer.

## Verification coverage

The PostgreSQL Testcontainers suite covers exact approval round-trip, cross-tenant invisibility, duplicate approval rejection and append-only update rejection. The adapter uses the existing migration/test role setup with a non-superuser, non-BYPASSRLS application role.

## Operational note

This migration persists approval evidence but does not by itself wire production host governance or authorization policies. Deployments must provide those ports and use the same transaction for approval/audit/idempotency. The policy publication workflow continues to append the immutable published policy snapshot through the existing policy-version store.
