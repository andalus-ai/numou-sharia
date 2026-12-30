package tech.kayys.numou.sharia.application.command;

import java.time.Clock;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.CompletionStage;
import tech.kayys.numou.sharia.application.port.*;

/** Authorized, tenant-bound and idempotent profile withdrawal orchestration. */
public final class ProfileWithdrawalCommandHandler {
    private final TrustedShariaScopePort scopes;
    private final ShariaAdministrationAuthorizationPort authorization;
    private final ShariaAdministrationIdempotencyPort idempotency;
    private final ShariaProfileVersionRepository profiles;
    private final ShariaLifecycleEventStore events;
    private final ShariaAuditPort audit;
    private final ShariaUnitOfWork unitOfWork;
    private final Clock clock;

    public ProfileWithdrawalCommandHandler(TrustedShariaScopePort scopes,
            ShariaAdministrationAuthorizationPort authorization, ShariaAdministrationIdempotencyPort idempotency,
            ShariaProfileVersionRepository profiles, ShariaLifecycleEventStore events,
            ShariaAuditPort audit, ShariaUnitOfWork unitOfWork, Clock clock) {
        this.scopes = Objects.requireNonNull(scopes);
        this.authorization = Objects.requireNonNull(authorization);
        this.idempotency = Objects.requireNonNull(idempotency);
        this.profiles = Objects.requireNonNull(profiles);
        this.events = Objects.requireNonNull(events);
        this.audit = Objects.requireNonNull(audit);
        this.unitOfWork = Objects.requireNonNull(unitOfWork);
        this.clock = Objects.requireNonNull(clock);
    }

    public CompletionStage<Void> handle(ProfileWithdrawalCommand command) {
        Objects.requireNonNull(command);
        var scope = Objects.requireNonNull(scopes.currentScope());
        var at = clock.instant();
        String resource = command.profileVersionId().value().toString();
        String fingerprint = ShariaCommandFingerprint.of("profile-withdrawal", resource, command.jurisdiction());
        return authorization.authorize(scope, ShariaAdministrationAuthorizationPort.Permission.PROFILE_WITHDRAW,
                resource).thenCompose(grant -> unitOfWork.execute(scope, tx ->
                idempotency.execute(scope, tx, command.idempotencyKey(), fingerprint, () ->
                profiles.findEffective(scope, tx, java.util.Optional.of(command.jurisdiction()), at).thenCompose(profile -> {
                    if (profile.isEmpty() || !profile.orElseThrow().id().equals(command.profileVersionId()))
                        return java.util.concurrent.CompletableFuture.failedFuture(
                                new IllegalStateException("Profile version is not active for this jurisdiction at command time"));
                    return events.appendProfileEvent(scope, tx, new ShariaLifecycleEventStore.ProfileLifecycleEvent(
                            command.profileVersionId(), ShariaLifecycleEventStore.ProfileEventType.WITHDRAWN,
                            at, grant.authorityReference(), grant.decisionReference()))
                            .thenCompose(ignored -> audit.append(scope, tx, new ShariaAuditPort.AuditRecord(
                                    "SHARIA_PROFILE_WITHDRAW", resource, at,
                                    Map.of("actorReference", grant.actorReference(),
                                            "authorityReference", grant.authorityReference(),
                                            "decisionReference", grant.decisionReference(),
                                            "jurisdiction", command.jurisdiction()))));
                }))));
    }
}
