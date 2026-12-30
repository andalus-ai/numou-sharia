package tech.kayys.numou.sharia.application.command;

import java.time.Clock;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.CompletionStage;
import tech.kayys.numou.sharia.application.port.*;
import tech.kayys.numou.sharia.domain.PolicyReviewSubmission;

/** Submits the current exact draft revision for qualified review without mutating its snapshot. */
public final class SubmitPolicyReviewHandler {
    private final TrustedShariaScopePort scopes;
    private final ShariaAdministrationAuthorizationPort authorization;
    private final ShariaAdministrationIdempotencyPort idempotency;
    private final PolicyDraftRevisionStore drafts;
    private final PolicyReviewWorkflowStore reviews;
    private final ShariaAuditPort audit;
    private final ShariaUnitOfWork unitOfWork;
    private final Clock clock;

    public SubmitPolicyReviewHandler(TrustedShariaScopePort scopes,
            ShariaAdministrationAuthorizationPort authorization, ShariaAdministrationIdempotencyPort idempotency,
            PolicyDraftRevisionStore drafts, PolicyReviewWorkflowStore reviews, ShariaAuditPort audit,
            ShariaUnitOfWork unitOfWork, Clock clock) {
        this.scopes = Objects.requireNonNull(scopes);
        this.authorization = Objects.requireNonNull(authorization);
        this.idempotency = Objects.requireNonNull(idempotency);
        this.drafts = Objects.requireNonNull(drafts);
        this.reviews = Objects.requireNonNull(reviews);
        this.audit = Objects.requireNonNull(audit);
        this.unitOfWork = Objects.requireNonNull(unitOfWork);
        this.clock = Objects.requireNonNull(clock);
    }

    public CompletionStage<Void> handle(SubmitPolicyReviewCommand command) {
        Objects.requireNonNull(command);
        var scope = Objects.requireNonNull(scopes.currentScope());
        String resource = command.revisionId().toString();
        String fingerprint = ShariaCommandFingerprint.of("submit-policy-review", resource);
        return authorization.authorize(scope,
                ShariaAdministrationAuthorizationPort.Permission.POLICY_REVIEW_SUBMIT, resource)
                .thenCompose(grant -> unitOfWork.execute(scope, tx ->
                        idempotency.execute(scope, tx, command.idempotencyKey(), fingerprint, () ->
                                drafts.findByRevisionId(scope, tx, command.revisionId()).thenCompose(found -> {
                                    if (found.isEmpty())
                                        return java.util.concurrent.CompletableFuture.failedFuture(
                                                new IllegalStateException("Draft revision does not exist in this owner scope"));
                                    var revision = found.orElseThrow();
                                    return drafts.latestRevision(scope, tx, revision.policyVersion().policyId())
                                            .thenCompose(latest -> {
                                                if (latest != revision.revisionNumber())
                                                    return java.util.concurrent.CompletableFuture.failedFuture(
                                                            new IllegalStateException("Only the latest draft revision can be submitted for review"));
                                                var submission = new PolicyReviewSubmission(UUID.randomUUID(),
                                                        revision.revisionId(), PolicyDraftDigest.of(revision.policyVersion()),
                                                        clock.instant(), grant.actorReference());
                                                String policyRef = revision.policyVersion().policyId().value().toString();
                                                return reviews.appendSubmission(scope, tx, submission)
                                                        .thenCompose(ignored -> audit.append(scope, tx,
                                                                new ShariaAuditPort.AuditRecord(
                                                                        "SHARIA_POLICY_REVIEW_SUBMITTED", policyRef,
                                                                        submission.submittedAt(),
                                                                        Map.of("actorReference", grant.actorReference(),
                                                                                "authorityReference", grant.authorityReference(),
                                                                                "decisionReference", grant.decisionReference(),
                                                                                "submissionId", submission.submissionId().toString(),
                                                                                "revisionId", revision.revisionId().toString(),
                                                                                "contentDigest", submission.contentDigest()))));
                                            });
                                }))));
    }
}
