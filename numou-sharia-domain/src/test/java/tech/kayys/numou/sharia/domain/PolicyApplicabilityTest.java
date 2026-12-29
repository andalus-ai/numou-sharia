package tech.kayys.numou.sharia.domain;
import static org.junit.jupiter.api.Assertions.*;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.Test;
class PolicyApplicabilityTest {
    private static final Instant NOW = Instant.parse("2026-06-01T00:00:00Z");
    private final PolicyApplicabilityEvaluator evaluator = new PolicyApplicabilityEvaluator();
    private final ProfileScope scope = new ProfileScope(ProfileScope.Kind.TENANT, "tenant:alpha");
    private PolicyVersion publishedPolicy() {
        Instant effective = NOW.minusSeconds(3600);
        PolicyVersion draft = new PolicyVersion(PolicyVersionId.newId(), PolicyId.newId(), 1, "Mudharabah policy",
                "syirkah.mudharabah", "Capital policy", List.of(new PolicyRule("R-1", PolicyRuleKind.REQUIRED,
                "Capital must be recorded", List.of())), List.of(StandardVersionId.newId()), List.of(),
                List.of(), List.of(), PolicyStatus.DRAFT, Optional.empty(), effective, Optional.empty(),
                Optional.empty(), Optional.empty(), Optional.empty(), Optional.empty(), Optional.empty());
        return draft.submitForReview().approve(new PolicyApproval("board:1", "resolution:1", effective))
                .publish(effective.plusSeconds(1));
    }
    private ShariaProfileVersion profile(PolicyVersion policy) {
        return new ShariaProfileVersion(ShariaProfileVersionId.newId(), ShariaProfileId.newId(), 1, scope, "ID",
                List.of(new ProfilePolicyBinding(policy.id(), Set.of("syirkah.mudharabah"), Set.of("capital"),
                        Set.of("id"))), List.of(), ShariaProfileStatus.DRAFT, NOW.minusSeconds(3600),
                Optional.empty(), Optional.empty(), Optional.empty()).publish(NOW.minusSeconds(1800));
    }
    private PolicyApplicabilityContext context(ProfileScope s, Optional<String> domain, Optional<String> activity,
            Optional<String> jurisdiction, Instant at) {
        return new PolicyApplicabilityContext(s, domain, activity, jurisdiction, at, Map.of("product", "mudharabah"));
    }
    @Test void resolvesExactPinnedPolicyAndRetainsProfileVersion() {
        PolicyVersion policy = publishedPolicy(); ShariaProfileVersion profile = profile(policy);
        ApplicabilityDecision result = evaluator.evaluate(Optional.of(profile), List.of(policy),
                context(scope, Optional.of("syirkah.mudharabah"), Optional.of("capital"), Optional.of("id"), NOW));
        assertEquals(ApplicabilityStatus.APPLICABLE, result.status());
        assertEquals(profile.id(), result.profileVersionId().orElseThrow());
        assertEquals(List.of(policy.id()), result.applicablePolicyVersions());
        assertEquals("PINNED_POLICY_MATCH", result.reasonCodes().get(0));
    }
    @Test void distinguishesMissingProfileAndMissingContext() {
        PolicyApplicabilityContext missingDomain = context(scope, Optional.empty(), Optional.empty(), Optional.empty(), NOW);
        assertEquals(ApplicabilityStatus.PROFILE_UNAVAILABLE,
                evaluator.evaluate(Optional.empty(), List.of(), missingDomain).status());
        PolicyApplicabilityContext missingJurisdiction = context(scope, Optional.of("syirkah.mudharabah"),
                Optional.empty(), Optional.empty(), NOW);
        assertEquals(ApplicabilityStatus.INSUFFICIENT_CONTEXT,
                evaluator.evaluate(Optional.of(profile(publishedPolicy())), List.of(), missingJurisdiction).status());
        assertEquals(ApplicabilityStatus.INSUFFICIENT_CONTEXT,
                evaluator.evaluate(Optional.of(profile(publishedPolicy())), List.of(), missingDomain).status());
    }
    @Test void distinguishesNoDomainBindingFromNoActivePinnedPolicy() {
        PolicyVersion policy = publishedPolicy(); ShariaProfileVersion profile = profile(policy);
        assertEquals(ApplicabilityStatus.NOT_APPLICABLE, evaluator.evaluate(Optional.of(profile), List.of(policy),
                context(scope, Optional.of("commerce.sale"), Optional.of("capital"), Optional.of("id"), NOW)).status());
        assertEquals(ApplicabilityStatus.NO_POLICY_FOUND, evaluator.evaluate(Optional.of(profile), List.of(),
                context(scope, Optional.of("syirkah.mudharabah"), Optional.of("capital"), Optional.of("id"), NOW)).status());
    }
    @Test void rejectsCrossTenantProfileReuse() {
        PolicyVersion policy = publishedPolicy(); ShariaProfileVersion profile = profile(policy);
        ProfileScope otherTenant = new ProfileScope(ProfileScope.Kind.TENANT, "tenant:beta");
        assertEquals(ApplicabilityStatus.SCOPE_MISMATCH, evaluator.evaluate(Optional.of(profile), List.of(policy),
                context(otherTenant, Optional.of("syirkah.mudharabah"), Optional.of("capital"), Optional.of("id"), NOW)).status());
    }
    @Test void requiresMissingBindingDimensionsInsteadOfAssumingWildcard() {
        PolicyVersion policy = publishedPolicy(); ShariaProfileVersion profile = profile(policy);
        ApplicabilityDecision result = evaluator.evaluate(Optional.of(profile), List.of(policy),
                context(scope, Optional.of("syirkah.mudharabah"), Optional.empty(), Optional.of("id"), NOW));
        assertEquals(ApplicabilityStatus.INSUFFICIENT_CONTEXT, result.status());
        assertEquals("ACTIVITY_REQUIRED", result.reasonCodes().get(0));
    }
    @Test void profileVersionsAreImmutableAcrossPublicationAndWithdrawal() {
        PolicyVersion policy = publishedPolicy();
        ShariaProfileVersion draft = new ShariaProfileVersion(ShariaProfileVersionId.newId(), ShariaProfileId.newId(),
                1, scope, "ID", List.of(new ProfilePolicyBinding(policy.id(), Set.of("syirkah.mudharabah"), Set.of(), Set.of())),
                List.of(), ShariaProfileStatus.DRAFT, NOW.minusSeconds(10), Optional.empty(), Optional.empty(), Optional.empty());
        ShariaProfileVersion published = draft.publish(NOW);
        ShariaProfileVersion withdrawn = published.withdraw(NOW.plusSeconds(10));
        assertEquals(ShariaProfileStatus.DRAFT, draft.status());
        assertEquals(ShariaProfileStatus.PUBLISHED, published.status());
        assertEquals(ShariaProfileStatus.WITHDRAWN, withdrawn.status());
        assertFalse(published.effectiveAt(NOW.minusSeconds(1)));
        assertTrue(withdrawn.effectiveAt(NOW.plusSeconds(5)));
        assertFalse(withdrawn.effectiveAt(NOW.plusSeconds(10)));
    }
    @Test void historicalEvaluationHonorsLaterPolicySupersession() {
        PolicyVersion original = publishedPolicy();
        PolicyVersion superseded = original.supersedeBy(PolicyVersionId.newId(), NOW.plusSeconds(100));
        ShariaProfileVersion profile = profile(original);
        assertEquals(ApplicabilityStatus.APPLICABLE, evaluator.evaluate(Optional.of(profile), List.of(superseded),
                context(scope, Optional.of("syirkah.mudharabah"), Optional.of("capital"), Optional.of("id"), NOW)).status());
        assertEquals(ApplicabilityStatus.NO_POLICY_FOUND, evaluator.evaluate(Optional.of(profile), List.of(superseded),
                context(scope, Optional.of("syirkah.mudharabah"), Optional.of("capital"), Optional.of("id"), NOW.plusSeconds(200))).status());
    }
}
