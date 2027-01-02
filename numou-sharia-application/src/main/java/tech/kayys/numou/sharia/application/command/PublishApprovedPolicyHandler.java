package tech.kayys.numou.sharia.application.command;

import java.time.Clock;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.CompletionStage;
import tech.kayys.numou.sharia.application.port.*;
import tech.kayys.numou.sharia.domain.PolicyStatus;

/** Publishes the exact approved immutable draft snapshot; publication time is not its effective date. */
public final class PublishApprovedPolicyHandler {
    private final TrustedShariaScopePort scopes;
    private final ShariaAdministrationAuthorizationPort authorization;
    private final ShariaAdministrationIdempotencyPort idempotency;
    private final PolicyDraftRevisionStore drafts;
    private final PolicyApprovalWorkflowStore approvals;
    private final ShariaPolicyVersionStore publishedPolicies;
    private final ShariaAuditPort audit;
    private final ShariaUnitOfWork unitOfWork;
    private final Clock clock;

    public PublishApprovedPolicyHandler(TrustedShariaScopePort scopes,
            ShariaAdministrationAuthorizationPort authorization, ShariaAdministrationIdempotencyPort idempotency,
            PolicyDraftRevisionStore drafts, PolicyApprovalWorkflowStore approvals,
            ShariaPolicyVersionStore publishedPolicies, ShariaAuditPort audit,
            ShariaUnitOfWork unitOfWork, Clock clock) {
        this.scopes = Objects.requireNonNull(scopes);
        this.authorization = Objects.requireNonNull(authorization);
        this.idempotency = Objects.requireNonNull(idempotency);
        this.drafts = Objects.requireNonNull(drafts);
        this.approvals = Objects.requireNonNull(approvals);
        this.publishedPolicies = Objects.requireNonNull(publishedPolicies);
        this.audit = Objects.requireNonNull(audit);
        this.unitOfWork = Objects.requireNonNull(unitOfWork);
        this.clock = Objects.requireNonNull(clock);
    }

    public CompletionStage<Void> handle(PublishApprovedPolicyCommand command) {
        Objects.requireNonNull(command);
        var scope = Objects.requireNonNull(scopes.currentScope());
        String resource = command.revisionId().toString();
        String fingerprint = ShariaCommandFingerprint.of("publish-approved-policy", resource);
        return authorization.authorize(scope,
                ShariaAdministrationAuthorizationPort.Permission.POLICY_PUBLISH, resource)
                .thenCompose(grant -> unitOfWork.execute(scope, tx ->
                        idempotency.execute(scope, tx, command.idempotencyKey(), fingerprint, () ->
                                drafts.findByRevisionId(scope, tx, command.revisionId()).thenCompose(found -> {
                                    if (found.isEmpty())
                                        return java.util.concurrent.CompletableFuture.failedFuture(
                                                new IllegalStateException("Approved draft revision is unavailable"));
                                    var revision = found.orElseThrow();
                                    String policyRef = revision.policyVersion().policyId().value().toString();
                                    return approvals.findApproval(scope, tx, revision.revisionId()).thenCompose(approvalFound -> {
                                        if (approvalFound.isEmpty())
                                            return java.util.concurrent.CompletableFuture.failedFuture(
                                                    new SecurityException("Policy revision has no formal approval"));
                                        var approval = approvalFound.orElseThrow();
                                        String digest = PolicyDraftDigest.of(revision.policyVersion());
                                        if (!PolicyDraftDigest.matches(revision.policyVersion(), approval.contentDigest()))
                                            return java.util.concurrent.CompletableFuture.failedFuture(
                                                    new IllegalStateException("Approved content digest no longer matches the exact draft revision"));
                                        if (revision.policyVersion().status() != PolicyStatus.DRAFT)
                                            return java.util.concurrent.CompletableFuture.failedFuture(
                                                    new IllegalStateException("Only an approved draft snapshot can be published"));
                                        var approved = revision.policyVersion().submitForReview().approve(approval.decision());
                                        var published = approved.publish(clock.instant());
                                        return publishedPolicies.append(scope, tx, published)
                                                .thenCompose(ignored -> audit.append(scope, tx,
                                                        new ShariaAuditPort.AuditRecord(
                                                                "SHARIA_POLICY_PUBLISHED", policyRef, published.publishedAt().orElseThrow(),
                                                                Map.of("publisherReference", grant.actorReference(),
                                                                        "authorityReference", grant.authorityReference(),
                                                                        "decisionReference", grant.decisionReference(),
                                                                        "revisionId", revision.revisionId().toString(),
                                                                        "contentDigest", digest,
                                                                        "policyVersionId", published.id().value().toString(),
                                                                        "effectiveFrom", published.effectiveFrom().toString()))));
                                    });
                                }))));
    }
}
