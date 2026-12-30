package tech.kayys.numou.sharia.application.command;

import static org.junit.jupiter.api.Assertions.*;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import tech.kayys.numou.foundation.domain.tenant.TenantId;
import tech.kayys.numou.sharia.application.port.*;
import tech.kayys.numou.sharia.domain.*;

class PolicyLifecycleCommandHandlerTest {
    private static final Instant NOW = Instant.parse("2026-12-30T00:00:00Z");
    private final ProfileScope owner = new ProfileScope(ProfileScope.Kind.TENANT, "tenant:test");
    private final ShariaExecutionScope scope =
            new ShariaExecutionScope(TenantId.of(UUID.fromString("b4e5c13c-1b20-4dc6-8c53-ec4f9d7c8a10")), owner);

    @Test
    void authorizesBeforeTransactionAndAppendsEventAndAuditAtomically() {
        PolicyVersion policy = publishedPolicy();
        AtomicInteger eventWrites = new AtomicInteger();
        AtomicInteger auditWrites = new AtomicInteger();
        AtomicInteger idempotencyCalls = new AtomicInteger();
        ShariaAdministrationAuthorizationPort authorization = (s, permission, resource) -> {
            assertEquals(scope, s);
            assertEquals(ShariaAdministrationAuthorizationPort.Permission.POLICY_WITHDRAW, permission);
            assertEquals(policy.id().value().toString(), resource);
            return CompletableFuture.completedFuture(new ShariaAdministrationAuthorizationPort.AuthorizationGrant(
                    "actor:reviewer", "authority:board", "resolution:42"));
        };
        ShariaAdministrationIdempotencyPort idempotency = (s, tx, key, fingerprint, operation) -> {
            assertEquals("request-1", key);
            assertEquals(64, fingerprint.length());
            idempotencyCalls.incrementAndGet();
            return operation.get();
        };
        ShariaPolicyVersionRepository repository = (s, tx, ids, at) ->
                CompletableFuture.completedFuture(ids.contains(policy.id()) ? List.of(policy) : List.of());
        ShariaLifecycleEventStore events = new ShariaLifecycleEventStore() {
            @Override public CompletionStage<Void> appendPolicyEvent(ShariaExecutionScope s, ShariaTransaction tx,
                    PolicyLifecycleEvent event) {
                assertEquals(ShariaLifecycleEventStore.PolicyEventType.WITHDRAWN, event.type());
                assertEquals("authority:board", event.authorityReference());
                eventWrites.incrementAndGet();
                return CompletableFuture.completedFuture(null);
            }
            @Override public CompletionStage<Void> appendProfileEvent(ShariaExecutionScope s, ShariaTransaction tx,
                    ProfileLifecycleEvent event) { return CompletableFuture.failedFuture(new UnsupportedOperationException()); }
        };
        ShariaAuditPort audit = (s, tx, record) -> {
            assertEquals("actor:reviewer", record.attributes().get("actorReference"));
            auditWrites.incrementAndGet();
            return CompletableFuture.completedFuture(null);
        };
        ShariaUnitOfWork uow = new ShariaUnitOfWork() {
            @Override public <T> CompletionStage<T> execute(ShariaExecutionScope s,
                    java.util.function.Function<ShariaTransaction, CompletionStage<T>> work) {
                assertEquals(scope, s);
                return work.apply(new ShariaTransaction() {});
            }
        };
        var handler = new PolicyLifecycleCommandHandler(() -> scope, authorization, idempotency, repository,
                events, audit, uow, Clock.fixed(NOW, ZoneOffset.UTC));

        handler.handle(new PolicyLifecycleCommand("request-1", policy.id(),
                PolicyLifecycleCommand.Action.WITHDRAW, Optional.empty())).toCompletableFuture().join();

        assertEquals(1, idempotencyCalls.get());
        assertEquals(1, eventWrites.get());
        assertEquals(1, auditWrites.get());
    }

    @Test
    void rejectsSupersessionWithoutAnActivePublishedSuccessor() {
        PolicyVersion policy = publishedPolicy();
        PolicyVersionId successor = PolicyVersionId.newId();
        var handler = new PolicyLifecycleCommandHandler(() -> scope,
                (s, permission, resource) -> CompletableFuture.completedFuture(
                        new ShariaAdministrationAuthorizationPort.AuthorizationGrant("actor", "authority", "resolution")),
                (s, tx, key, fingerprint, operation) -> operation.get(),
                (s, tx, ids, at) -> CompletableFuture.completedFuture(List.of(policy)),
                new ShariaLifecycleEventStore() {
                    @Override public CompletionStage<Void> appendPolicyEvent(ShariaExecutionScope s, ShariaTransaction tx,
                            PolicyLifecycleEvent event) { return CompletableFuture.completedFuture(null); }
                    @Override public CompletionStage<Void> appendProfileEvent(ShariaExecutionScope s, ShariaTransaction tx,
                            ProfileLifecycleEvent event) { return CompletableFuture.completedFuture(null); }
                },
                (s, tx, record) -> CompletableFuture.completedFuture(null),
                new ShariaUnitOfWork() {
                    @Override public <T> CompletionStage<T> execute(ShariaExecutionScope s,
                            java.util.function.Function<ShariaTransaction, CompletionStage<T>> work) {
                        return work.apply(new ShariaTransaction() {});
                    }
                }, Clock.fixed(NOW, ZoneOffset.UTC));

        assertThrows(RuntimeException.class, () -> handler.handle(new PolicyLifecycleCommand("request-2", policy.id(),
                PolicyLifecycleCommand.Action.SUPERSEDE, Optional.of(successor))).toCompletableFuture().join());
    }

    private PolicyVersion publishedPolicy() {
        PolicyVersion draft = new PolicyVersion(PolicyVersionId.newId(), PolicyId.newId(), 1, "Policy",
                "syirkah.mudharabah", "Statement",
                List.of(new PolicyRule("R1", PolicyRuleKind.REQUIRED, "Rule", List.of())),
                List.of(StandardVersionId.newId()), List.of(), List.of(), List.of(), PolicyStatus.DRAFT,
                Optional.empty(), NOW.minusSeconds(100), Optional.empty(), Optional.empty(), Optional.empty(),
                Optional.empty(), Optional.empty(), Optional.empty(), Optional.empty());
        return draft.submitForReview().approve(new PolicyApproval("authority", "resolution", NOW.minusSeconds(90)))
                .publish(NOW.minusSeconds(80));
    }
}
