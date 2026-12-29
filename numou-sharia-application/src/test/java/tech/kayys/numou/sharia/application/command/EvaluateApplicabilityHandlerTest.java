package tech.kayys.numou.sharia.application.command;
import static org.junit.jupiter.api.Assertions.*;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;
import org.junit.jupiter.api.Test;
import tech.kayys.numou.sharia.application.port.*;
import tech.kayys.numou.sharia.domain.*;
class EvaluateApplicabilityHandlerTest {
    private static final Instant NOW = Instant.parse("2026-12-29T00:00:00Z");
    private final ProfileScope scope = new ProfileScope(ProfileScope.Kind.TENANT, "tenant:test");

    @Test void resolvesScopeFromTrustedPortAndAtomicallyAppendsDecisionAndAudit() {
        PolicyVersion policy = policy();
        ShariaProfileVersion profile = profile(policy);
        List<String> writes = new ArrayList<>();
        EvaluateApplicabilityHandler handler = handler(Optional.of(profile), List.of(policy), writes);
        ApplicabilityDecision result = handler.handle(command()).toCompletableFuture().join();
        assertEquals(ApplicabilityStatus.APPLICABLE, result.status());
        assertEquals(List.of("decision", "audit"), writes);
    }

    @Test void missingProfileIsRecordedAsAnExplainableDecision() {
        List<String> writes = new ArrayList<>();
        ApplicabilityDecision result = handler(Optional.empty(), List.of(), writes)
                .handle(command()).toCompletableFuture().join();
        assertEquals(ApplicabilityStatus.PROFILE_UNAVAILABLE, result.status());
        assertEquals(List.of("decision", "audit"), writes);
    }

    @Test void idempotencyKeyIsScopedAndReceivesStableRequestFingerprint() {
        List<String> writes = new ArrayList<>();
        final String[] observed = new String[3];
        ApplicabilityIdempotencyPort idempotency = (s, key, fingerprint, operation) -> {
            observed[0] = s.ownerReference(); observed[1] = key; observed[2] = fingerprint;
            return operation.get();
        };
        EvaluateApplicabilityHandler h = handler(Optional.empty(), List.of(), writes, idempotency);
        h.handle(command()).toCompletableFuture().join();
        assertEquals("tenant:test", observed[0]);
        assertEquals("request-1", observed[1]);
        assertEquals(64, observed[2].length());
    }

    private EvaluateApplicabilityHandler handler(Optional<ShariaProfileVersion> profile, List<PolicyVersion> policyList,
            List<String> writes) {
        return handler(profile, policyList, writes, (s, k, f, op) -> op.get());
    }
    private EvaluateApplicabilityHandler handler(Optional<ShariaProfileVersion> profile, List<PolicyVersion> policyList,
            List<String> writes, ApplicabilityIdempotencyPort idempotency) {
        return new EvaluateApplicabilityHandler(() -> scope,
                (s, at) -> { assertEquals(scope, s); return CompletableFuture.completedFuture(profile); },
                (s, ids) -> { assertEquals(scope, s); return CompletableFuture.completedFuture(policyList); },
                (s, id, decision) -> { writes.add("decision"); return CompletableFuture.completedFuture(null); },
                (s, record) -> { writes.add("audit"); return CompletableFuture.completedFuture(null); },
                new ShariaUnitOfWork() {
                    @Override public <T> CompletionStage<T> execute(java.util.function.Supplier<CompletionStage<T>> work) {
                        try { return work.get(); }
                        catch (RuntimeException e) { return CompletableFuture.failedFuture(e); }
                    }
                },
                idempotency, new PolicyApplicabilityEvaluator(), Clock.fixed(NOW, ZoneOffset.UTC));
    }
    private EvaluateApplicabilityCommand command() {
        return new EvaluateApplicabilityCommand("request-1", Optional.of("syirkah.mudharabah"),
                Optional.of("capital"), Optional.of("id"), Map.of("product", "mudharabah"));
    }
    private PolicyVersion policy() {
        PolicyVersion draft = new PolicyVersion(PolicyVersionId.newId(), PolicyId.newId(), 1, "Policy",
                "syirkah.mudharabah", "Statement", List.of(new PolicyRule("R1", PolicyRuleKind.REQUIRED, "Rule", List.of())),
                List.of(StandardVersionId.newId()), List.of(), List.of(), List.of(), PolicyStatus.DRAFT,
                Optional.empty(), NOW.minusSeconds(100), Optional.empty(), Optional.empty(), Optional.empty(),
                Optional.empty(), Optional.empty(), Optional.empty());
        return draft.submitForReview().approve(new PolicyApproval("authority", "resolution", NOW.minusSeconds(90)))
                .publish(NOW.minusSeconds(80));
    }
    private ShariaProfileVersion profile(PolicyVersion policy) {
        return new ShariaProfileVersion(ShariaProfileVersionId.newId(), ShariaProfileId.newId(), 1, scope, "id",
                List.of(new ProfilePolicyBinding(policy.id(), Set.of("syirkah.mudharabah"), Set.of("capital"), Set.of("id"))),
                List.of(), ShariaProfileStatus.DRAFT, NOW.minusSeconds(100), Optional.empty(),
                Optional.empty(), Optional.empty()).publish(NOW.minusSeconds(90));
    }
}
