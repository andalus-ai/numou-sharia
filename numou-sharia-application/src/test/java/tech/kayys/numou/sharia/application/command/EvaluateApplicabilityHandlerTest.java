package tech.kayys.numou.sharia.application.command;

import static org.junit.jupiter.api.Assertions.*;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;
import org.junit.jupiter.api.Test;
import tech.kayys.numou.foundation.domain.tenant.TenantId;
import tech.kayys.numou.sharia.application.port.*;
import tech.kayys.numou.sharia.domain.*;

class EvaluateApplicabilityHandlerTest {
    private static final Instant NOW = Instant.parse("2026-12-29T00:00:00Z");
    private final ProfileScope ownerScope = new ProfileScope(ProfileScope.Kind.TENANT, "tenant:test");
    private final ShariaExecutionScope executionScope =
            new ShariaExecutionScope(TenantId.of(UUID.fromString("b4e5c13c-1b20-4dc6-8c53-ec4f9d7c8a10")), ownerScope);

    @Test
    void resolvesTrustedTenantAndOwnerScopeAndAppendsDecisionAndAudit() {
        PolicyVersion policy = policy();
        ShariaProfileVersion profile = profile(policy);
        List<String> writes = new ArrayList<>();
        EvaluateApplicabilityHandler handler = handler(Optional.of(profile), List.of(policy), writes, (s, tx, k, f, op) -> op.get());

        ApplicabilityDecision result = handler.handle(command()).toCompletableFuture().join();

        assertEquals(ApplicabilityStatus.APPLICABLE, result.status());
        assertEquals(List.of("transaction.begin", "decision", "audit", "transaction.commit"), writes);
    }

    @Test
    void missingProfileIsRecordedAsAnExplainableDecision() {
        List<String> writes = new ArrayList<>();
        ApplicabilityDecision result = handler(Optional.empty(), List.of(), writes, (s, tx, k, f, op) -> op.get())
                .handle(command()).toCompletableFuture().join();

        assertEquals(ApplicabilityStatus.PROFILE_UNAVAILABLE, result.status());
        assertEquals(List.of("transaction.begin", "decision", "audit", "transaction.commit"), writes);
    }

    @Test
    void idempotencyAndAllEvidenceWritesRunInsideOneTenantTransaction() {
        PolicyVersion policy = policy();
        ShariaProfileVersion profile = profile(policy);
        List<String> order = new ArrayList<>();
        ApplicabilityIdempotencyPort idempotency = (scope, transaction, key, fingerprint, operation) -> {
            assertEquals(executionScope, scope);
            assertEquals("request-1", key);
            assertEquals(64, fingerprint.length());
            order.add("idempotency.reserve");
            return operation.get().thenApply(result -> {
                order.add("idempotency.complete");
                return result;
            });
        };
        EvaluateApplicabilityHandler handler = handler(Optional.of(profile), List.of(policy), order, idempotency, true);

        handler.handle(command()).toCompletableFuture().join();

        assertEquals(List.of("transaction.begin", "idempotency.reserve", "profile.read", "policy.read",
                "decision.append", "audit.append", "idempotency.complete", "transaction.commit"), order);
    }

    @Test
    void failedAuditAppendPreventsIdempotencyCompletionAndTransactionCommit() {
        List<String> order = new ArrayList<>();
        ApplicabilityIdempotencyPort idempotency = (scope, transaction, key, fingerprint, operation) -> {
            order.add("idempotency.reserve");
            return operation.get().thenApply(result -> {
                order.add("idempotency.complete");
                return result;
            });
        };
        EvaluateApplicabilityHandler handler = new EvaluateApplicabilityHandler(
                () -> executionScope,
                (s, tx, jurisdiction, at) -> CompletableFuture.completedFuture(Optional.empty()),
                (s, tx, ids, at) -> CompletableFuture.completedFuture(List.of()),
                (s, tx, id, decision) -> {
                    order.add("decision.append");
                    return CompletableFuture.completedFuture(null);
                },
                (s, tx, record) -> {
                    order.add("audit.append");
                    return CompletableFuture.failedFuture(new IllegalStateException("audit unavailable"));
                },
                transaction(order), idempotency, new PolicyApplicabilityEvaluator(), Clock.fixed(NOW, ZoneOffset.UTC));

        assertThrows(RuntimeException.class, () -> handler.handle(command()).toCompletableFuture().join());
        assertEquals(List.of("transaction.begin", "idempotency.reserve", "decision.append", "audit.append",
                "transaction.rollback"), order);
    }

    private EvaluateApplicabilityHandler handler(Optional<ShariaProfileVersion> profile, List<PolicyVersion> policyList,
            List<String> order, ApplicabilityIdempotencyPort idempotency) {
        return handler(profile, policyList, order, idempotency, false);
    }

    private EvaluateApplicabilityHandler handler(Optional<ShariaProfileVersion> profile, List<PolicyVersion> policyList,
            List<String> order, ApplicabilityIdempotencyPort idempotency, boolean recordReads) {
        return new EvaluateApplicabilityHandler(() -> executionScope,
                (s, tx, jurisdiction, at) -> {
                    assertEquals(executionScope, s);
                    if (recordReads) order.add("profile.read");
                    return CompletableFuture.completedFuture(profile);
                },
                (s, tx, ids, at) -> {
                    assertEquals(executionScope, s);
                    if (recordReads) order.add("policy.read");
                    return CompletableFuture.completedFuture(policyList);
                },
                (s, tx, id, decision) -> {
                    assertEquals(executionScope, s);
                    order.add(recordReads ? "decision.append" : "decision");
                    return CompletableFuture.completedFuture(null);
                },
                (s, tx, record) -> {
                    assertEquals(executionScope, s);
                    order.add(recordReads ? "audit.append" : "audit");
                    return CompletableFuture.completedFuture(null);
                },
                transaction(order), idempotency, new PolicyApplicabilityEvaluator(), Clock.fixed(NOW, ZoneOffset.UTC));
    }

    private ShariaUnitOfWork transaction(List<String> order) {
        return new ShariaUnitOfWork() {
            @Override
            public <T> CompletionStage<T> execute(ShariaExecutionScope scope,
                    java.util.function.Function<ShariaTransaction, CompletionStage<T>> work) {
                assertEquals(executionScope, scope);
                order.add("transaction.begin");
                try {
                    return work.apply(new ShariaTransaction() {}).thenApply(result -> {
                        order.add("transaction.commit");
                        return result;
                    }).exceptionallyCompose(error -> {
                        order.add("transaction.rollback");
                        return CompletableFuture.failedFuture(error);
                    });
                } catch (RuntimeException error) {
                    order.add("transaction.rollback");
                    return CompletableFuture.failedFuture(error);
                }
            }
        };
    }

    private EvaluateApplicabilityCommand command() {
        return new EvaluateApplicabilityCommand("request-1", Optional.of("syirkah.mudharabah"),
                Optional.of("capital"), Optional.of("id"), Map.of("product", "mudharabah"));
    }

    private PolicyVersion policy() {
        PolicyVersion draft = new PolicyVersion(PolicyVersionId.newId(), PolicyId.newId(), 1, "Policy",
                "syirkah.mudharabah", "Statement",
                List.of(new PolicyRule("R1", PolicyRuleKind.REQUIRED, "Rule", List.of())),
                List.of(StandardVersionId.newId()), List.of(), List.of(), List.of(), PolicyStatus.DRAFT,
                Optional.empty(), NOW.minusSeconds(100), Optional.empty(), Optional.empty(), Optional.empty(),
                Optional.empty(), Optional.empty(), Optional.empty());
        return draft.submitForReview().approve(new PolicyApproval("authority", "resolution", NOW.minusSeconds(90)))
                .publish(NOW.minusSeconds(80));
    }

    private ShariaProfileVersion profile(PolicyVersion policy) {
        return new ShariaProfileVersion(ShariaProfileVersionId.newId(), ShariaProfileId.newId(), 1, ownerScope, "id",
                List.of(new ProfilePolicyBinding(policy.id(), Set.of("syirkah.mudharabah"), Set.of("capital"), Set.of("id"))),
                List.of(), ShariaProfileStatus.DRAFT, NOW.minusSeconds(100), Optional.empty(),
                Optional.empty(), Optional.empty()).publish(NOW.minusSeconds(90));
    }
}
