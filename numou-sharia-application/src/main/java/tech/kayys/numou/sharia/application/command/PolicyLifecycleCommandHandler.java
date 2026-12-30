package tech.kayys.numou.sharia.application.command;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.CompletionStage;
import tech.kayys.numou.sharia.application.port.*;
import tech.kayys.numou.sharia.domain.PolicyVersionId;

/** Authorized, tenant-bound policy withdrawal/supersession orchestration. */
public final class PolicyLifecycleCommandHandler {
    private final TrustedShariaScopePort scopes;
    private final ShariaAdministrationAuthorizationPort authorization;
    private final ShariaPolicyVersionRepository policies;
    private final ShariaLifecycleEventStore events;
    private final ShariaAuditPort audit;
    private final ShariaUnitOfWork unitOfWork;
    private final Clock clock;

    public PolicyLifecycleCommandHandler(TrustedShariaScopePort scopes,
            ShariaAdministrationAuthorizationPort authorization, ShariaPolicyVersionRepository policies,
            ShariaLifecycleEventStore events, ShariaAuditPort audit, ShariaUnitOfWork unitOfWork, Clock clock) {
        this.scopes = Objects.requireNonNull(scopes);
        this.authorization = Objects.requireNonNull(authorization);
        this.policies = Objects.requireNonNull(policies);
        this.events = Objects.requireNonNull(events);
        this.audit = Objects.requireNonNull(audit);
        this.unitOfWork = Objects.requireNonNull(unitOfWork);
        this.clock = Objects.requireNonNull(clock);
    }

    public CompletionStage<Void> handle(PolicyLifecycleCommand command) {
        Objects.requireNonNull(command);
        ShariaExecutionScope scope = Objects.requireNonNull(scopes.currentScope());
        Instant at = clock.instant();
        var permission = command.action() == PolicyLifecycleCommand.Action.WITHDRAW
                ? ShariaAdministrationAuthorizationPort.Permission.POLICY_WITHDRAW
                : ShariaAdministrationAuthorizationPort.Permission.POLICY_SUPERSEDE;
        return authorization.authorize(scope, permission, command.policyVersionId().value().toString())
                .thenCompose(grant -> unitOfWork.execute(scope, tx -> {
                    List<PolicyVersionId> ids = command.successorVersionId()
                            .map(id -> List.of(command.policyVersionId(), id)).orElseGet(() -> List.of(command.policyVersionId()));
                    return policies.findByIds(scope, tx, ids, at).thenCompose(found -> {
                        if (found.stream().noneMatch(p -> p.id().equals(command.policyVersionId())))
                            return java.util.concurrent.CompletableFuture.failedFuture(
                                    new IllegalStateException("Policy version is not published and active at command time"));
                        if (command.successorVersionId().isPresent()
                                && found.stream().noneMatch(p -> p.id().equals(command.successorVersionId().orElseThrow())))
                            return java.util.concurrent.CompletableFuture.failedFuture(
                                    new IllegalStateException("Superseding policy version must be published and active"));
                        var eventType = command.action() == PolicyLifecycleCommand.Action.WITHDRAW
                                ? ShariaLifecycleEventStore.PolicyEventType.WITHDRAWN
                                : ShariaLifecycleEventStore.PolicyEventType.SUPERSEDED;
                        return events.appendPolicyEvent(scope, tx, new ShariaLifecycleEventStore.PolicyLifecycleEvent(
                                command.policyVersionId(), eventType, at, grant.authorityReference(), grant.decisionReference(),
                                command.successorVersionId()))
                                .thenCompose(ignored -> audit.append(scope, tx, new ShariaAuditPort.AuditRecord(
                                        "SHARIA_POLICY_" + command.action().name(), command.policyVersionId().value().toString(),
                                        at, Map.of("actorReference", grant.actorReference(),
                                                "authorityReference", grant.authorityReference(),
                                                "decisionReference", grant.decisionReference(),
                                                "successorVersionId", command.successorVersionId()
                                                        .map(id -> id.value().toString()).orElse("")))));
                    });
                }));
    }
}
