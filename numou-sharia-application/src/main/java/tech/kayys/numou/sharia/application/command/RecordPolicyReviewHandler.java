package tech.kayys.numou.sharia.application.command;

import java.time.Clock;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.CompletionStage;
import tech.kayys.numou.sharia.application.port.*;
import tech.kayys.numou.sharia.domain.PolicyReviewDecision;

/** Records a qualified review recommendation against the exact immutable revision and digest submitted. */
public final class RecordPolicyReviewHandler {
    private final TrustedShariaScopePort scopes;
    private final ShariaAdministrationAuthorizationPort authorization;
    private final ShariaAdministrationIdempotencyPort idempotency;
    private final PolicyReviewWorkflowStore reviews;
    private final PolicyDraftRevisionStore drafts;
    private final ShariaReviewGovernancePort governance;
    private final ShariaAuditPort audit;
    private final ShariaUnitOfWork unitOfWork;
    private final Clock clock;

    public RecordPolicyReviewHandler(TrustedShariaScopePort scopes,
            ShariaAdministrationAuthorizationPort authorization, ShariaAdministrationIdempotencyPort idempotency,
            PolicyReviewWorkflowStore reviews, PolicyDraftRevisionStore drafts,
            ShariaReviewGovernancePort governance, ShariaAuditPort audit, ShariaUnitOfWork unitOfWork, Clock clock) {
        this.scopes = Objects.requireNonNull(scopes);
        this.authorization = Objects.requireNonNull(authorization);
        this.idempotency = Objects.requireNonNull(idempotency);
        this.reviews = Objects.requireNonNull(reviews);
        this.drafts = Objects.requireNonNull(drafts);
        this.governance = Objects.requireNonNull(governance);
        this.audit = Objects.requireNonNull(audit);
        this.unitOfWork = Objects.requireNonNull(unitOfWork);
        this.clock = Objects.requireNonNull(clock);
    }

    public CompletionStage<Void> handle(RecordPolicyReviewCommand command) {
        Objects.requireNonNull(command);
        var scope = Objects.requireNonNull(scopes.currentScope());
        String resource = command.submissionId().toString();
        String fingerprint = ShariaCommandFingerprint.of("record-policy-review", resource,
                command.outcome().name(), command.rationale());
        return authorization.authorize(scope,
                ShariaAdministrationAuthorizationPort.Permission.POLICY_REVIEW_DECIDE, resource)
                .thenCompose(grant -> unitOfWork.execute(scope, tx ->
                        idempotency.execute(scope, tx, command.idempotencyKey(), fingerprint, () ->
                                reviews.findSubmission(scope, tx, command.submissionId()).thenCompose(found -> {
                                    if (found.isEmpty())
                                        return java.util.concurrent.CompletableFuture.failedFuture(
                                                new IllegalStateException("Review submission does not exist in this owner scope"));
                                    var submission = found.orElseThrow();
                                    return drafts.findByRevisionId(scope, tx, submission.revisionId()).thenCompose(revisionFound -> {
                                        if (revisionFound.isEmpty())
                                            return java.util.concurrent.CompletableFuture.failedFuture(
                                                    new IllegalStateException("Submitted draft revision is unavailable"));
                                        var revision = revisionFound.orElseThrow();
                                        String policyRef = revision.policyVersion().policyId().value().toString();
                                        String currentDigest = PolicyDraftDigest.of(revision.policyVersion());
                                        if (!PolicyDraftDigest.matches(revision.policyVersion(), submission.contentDigest()))
                                            return java.util.concurrent.CompletableFuture.failedFuture(
                                                    new IllegalStateException("Review submission digest does not match the immutable draft revision"));
                                        return governance.requiresIndependentReviewer(scope, policyRef).thenCompose(independent -> {
                                            if (independent && grant.actorReference().equals(revision.recordedBy()))
                                                return java.util.concurrent.CompletableFuture.failedFuture(
                                                        new SecurityException("The draft author cannot review their own submission under this governance profile"));
                                            var decision = new PolicyReviewDecision(UUID.randomUUID(), submission.submissionId(),
                                                    submission.revisionId(), submission.contentDigest(), command.outcome(),
                                                    grant.actorReference(), grant.authorityReference(), grant.decisionReference(),
                                                    clock.instant(), command.rationale());
                                            return reviews.appendDecision(scope, tx, decision)
                                                    .thenCompose(ignored -> audit.append(scope, tx,
                                                            new ShariaAuditPort.AuditRecord(
                                                                    "SHARIA_POLICY_REVIEW_" + command.outcome().name(),
                                                                    policyRef, decision.decidedAt(),
                                                                    Map.of("reviewerReference", grant.actorReference(),
                                                                            "authorityReference", grant.authorityReference(),
                                                                            "decisionReference", grant.decisionReference(),
                                                                            "submissionId", submission.submissionId().toString(),
                                                                            "revisionId", submission.revisionId().toString(),
                                                                            "contentDigest", submission.contentDigest(),
                                                                            "rationale", command.rationale()))));
                                        });
                                    });
                                }))));
    }
}
