package tech.kayys.numou.sharia.application.command;

import java.time.Clock;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.CompletionStage;
import tech.kayys.numou.sharia.application.port.*;
import tech.kayys.numou.sharia.domain.PolicyDraftRevision;

/** Authorized optimistic append of a new immutable policy draft revision. */
public final class SavePolicyDraftHandler {
    private final TrustedShariaScopePort scopes;
    private final ShariaAdministrationAuthorizationPort authorization;
    private final ShariaAdministrationIdempotencyPort idempotency;
    private final PolicyDraftRevisionStore drafts;
    private final ShariaAuditPort audit;
    private final ShariaUnitOfWork unitOfWork;
    private final Clock clock;

    public SavePolicyDraftHandler(TrustedShariaScopePort scopes,
            ShariaAdministrationAuthorizationPort authorization,
            ShariaAdministrationIdempotencyPort idempotency, PolicyDraftRevisionStore drafts,
            ShariaAuditPort audit, ShariaUnitOfWork unitOfWork, Clock clock) {
        this.scopes = Objects.requireNonNull(scopes);
        this.authorization = Objects.requireNonNull(authorization);
        this.idempotency = Objects.requireNonNull(idempotency);
        this.drafts = Objects.requireNonNull(drafts);
        this.audit = Objects.requireNonNull(audit);
        this.unitOfWork = Objects.requireNonNull(unitOfWork);
        this.clock = Objects.requireNonNull(clock);
    }

    public CompletionStage<Void> handle(SavePolicyDraftCommand command) {
        Objects.requireNonNull(command);
        var scope = Objects.requireNonNull(scopes.currentScope());
        var version = command.policyVersion();
        String policyRef = version.policyId().value().toString();
        String fingerprint = ShariaCommandFingerprint.of("save-policy-draft", policyRef,
                Integer.toString(command.expectedPreviousRevision()), version.toString());
        return authorization.authorize(scope, ShariaAdministrationAuthorizationPort.Permission.POLICY_DRAFT_CREATE,
                policyRef).thenCompose(grant -> {
            var revision = new PolicyDraftRevision(UUID.randomUUID(), version,
                    command.expectedPreviousRevision() + 1, clock.instant(), grant.actorReference());
            return unitOfWork.execute(scope, tx ->
                    idempotency.execute(scope, tx, command.idempotencyKey(), fingerprint, () ->
                            drafts.append(scope, tx, revision, command.expectedPreviousRevision())
                                    .thenCompose(ignored -> audit.append(scope, tx, new ShariaAuditPort.AuditRecord(
                                            "SHARIA_POLICY_DRAFT_REVISION_APPENDED", policyRef, revision.recordedAt(),
                                            Map.of("actorReference", grant.actorReference(),
                                                    "authorityReference", grant.authorityReference(),
                                                    "decisionReference", grant.decisionReference(),
                                                    "revisionId", revision.revisionId().toString(),
                                                    "revisionNumber", Integer.toString(revision.revisionNumber())))))));
        });
    }
}
