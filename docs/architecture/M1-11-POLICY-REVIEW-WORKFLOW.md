# M1.11 — Policy Review Submission and Decisions

## Scope

M1.11 adds the first review workflow on top of immutable policy draft revisions.

- A submission pins one exact draft revision and SHA-256 content digest.
- Only the latest draft revision can be submitted.
- A submitted revision is immutable; later edits create another revision and require another submission.
- Review recommendations are append-only and attributed to the authenticated reviewer, authority and resolution.
- Outcomes are recommendations: ACCEPTED, CHANGES_REQUESTED or REJECTED. ACCEPTED is not policy approval or publication.
- Host governance configuration determines whether the author must be independent from reviewers.
- Submission/decision writes, idempotency and audit use the existing tenant-bound unit of work.
- PostgreSQL enforces tenant RLS, immutable records and one submission per revision / one decision per reviewer per submission.

## Explicit boundaries

This milestone does not approve or publish policies. Final approval and publication remain separate commands and must bind to the exact reviewed revision, required reviewer quorum and authority resolution. Sharia jurisprudential conclusions remain human-governed; this workflow does not automate fiqh judgments.
