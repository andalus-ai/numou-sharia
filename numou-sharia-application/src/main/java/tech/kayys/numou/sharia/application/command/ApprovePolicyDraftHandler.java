package tech.kayys.numou.sharia.application.command;

import java.time.Clock;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.CompletionStage;
import tech.kayys.numou.sharia.application.port.*;
import tech.kayys.numou.sharia.domain.PolicyApproval;
import tech.kayys.numou.sharia.domain.PolicyFormalApproval;

/** Records formal approval only after host governance confirms the exact revision is eligible. */
public final class ApprovePolicyDraftHandler {
    private final TrustedShariaScopePort scopes;
    private final ShariaAdministrationAuthorizationPort authorization;
    private final ShariaAdministrationIdempotencyPort idempotency;
    private final PolicyDraftRevisionStore drafts;
    private final ShariaPolicyApprovalGovernancePort governance;
    private final PolicyApprovalWorkflowStore approvals;
    private final ShariaAuditPort audit;
    private final ShariaUnitOfWork unitOfWork;
    private final Clock clock;

    public ApprovePolicyDraftHandler(TrustedShariaScopePort scopes,
            ShariaAdministrationAuthorizationPort authorization, ShariaAdministrationIdempotencyPort idempotency,
            PolicyDraftRevisionStore drafts, ShariaPolicyApprovalGovernancePort governance,
            PolicyApprovalWorkflowStore approvals, ShariaAuditPort audit, ShariaUnitOfWork unitOfWork, Clock clock) {
        this.scopes = Objects.requireNonNull(scopes);
        this.authorization = Objects.requireNonNull(authorization);
        this.idempotency = Objects.requireNonNull(idempotency);
        this.drafts = Objects.requireNonNull(drafts);
        this.governance = Objects.requireNonNull(governance);
        this.approvals = Objects.requireNonNull(approvals);
        this.audit = Objects.requireNonNull(audit);
        this.unitOfWork = Objects.requireNonNull(unitOfWork);
        this.clock = Objects.requireNonNull(clock);
    }

    public CompletionStage<Void> handle(ApprovePolicyDraftCommand command) {
        Objects.requireNonNull(command);
        var scope = Objects.requireNonNull(scopes.currentScope());
        String resource = command.revisionId().toString();
        String fingerprint = ShariaCommandFingerprint.of("approve-policy-draft", resource);
        return authorization.authorize(scope,
                ShariaAdministrationAuthorizationPort.Permission.POLICY_APPROVE, resource)
                .thenCompose(grant -> unitOfWork.execute(scope, tx ->
                        idempotency.execute(scope, tx, command.idempotencyKey(), fingerprint, () ->
                                drafts.findByRevisionId(scope, tx, command.revisionId()).thenCompose(found -> {
                                    if (found.isEmpty())
                                        return java.util.concurrent.CompletableFuture.failedFuture(
                                                new IllegalStateException("Draft revision does not exist in this owner scope"));
                                    var revision = found.orElseThrow();
                                    String policyRef = revision.policyVersion().policyId().value().toString();
                                    String digest = PolicyDraftDigest.of(revision.policyVersion());
                                    return drafts.latestRevision(scope, tx, revision.policyVersion().policyId())
                                            .thenCompose(latest -> {
                                                if (latest != revision.revisionNumber())
                                                    return java.util.concurrent.CompletableFuture.failedFuture(
                                                            new IllegalStateException("Only the latest draft revision may be approved"));
                                                return governance.evaluate(scope, policyRef, revision.revisionId(), digest,
                                                        grant.actorReference()).thenCompose(eligibility -> {
                                                    if (!eligibility.eligible())
                                                        return java.util.concurrent.CompletableFuture.failedFuture(
                                                                new SecurityException("Policy approval is not eligible: " + eligibility.reasonCode()));
                                                    var decision = new PolicyApproval(grant.authorityReference(),
                                                            grant.decisionReference(), clock.instant());
                                                    var approval = new PolicyFormalApproval(UUID.randomUUID(),
                                                            revision.revisionId(), digest, decision,
                                                            grant.actorReference(), decision.approvedAt());
                                                    return approvals.appendApproval(scope, tx, approval)
                                                            .thenCompose(ignored -> audit.append(scope, tx,
                                                                    new ShariaAuditPort.AuditRecord(
                                                                            "SHARIA_POLICY_FORMALLY_APPROVED", policyRef,
                                                                            approval.recordedAt(),
                                                                            Map.of("approverReference", grant.actorReference(),
                                                                                    "authorityReference", grant.authorityReference(),
                                                                                    "decisionReference", grant.decisionReference(),
                                                                                    "revisionId", revision.revisionId().toString(),
                                                                                    "contentDigest", digest,
                                                                                    "governanceReasonCode", eligibility.reasonCode()))));
                                                });
                                            });
                                }))));
    }
}
