package tech.kayys.numou.sharia.domain;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;
public final class PolicyApplicabilityEvaluator {
    public ApplicabilityDecision evaluate(Optional<ShariaProfileVersion> profile,
            List<PolicyVersion> policyVersions, PolicyApplicabilityContext context) {
        Objects.requireNonNull(profile, "profile"); Objects.requireNonNull(policyVersions, "policyVersions");
        Objects.requireNonNull(context, "context");
        if (profile.isEmpty())
            return decision(ApplicabilityStatus.PROFILE_UNAVAILABLE, Optional.empty(), context, "PROFILE_NOT_RESOLVED");
        ShariaProfileVersion selectedProfile = profile.orElseThrow();
        if (!selectedProfile.scope().equals(context.scope()))
            return decision(ApplicabilityStatus.SCOPE_MISMATCH, Optional.of(selectedProfile.id()), context, "PROFILE_SCOPE_MISMATCH");
        if (!selectedProfile.effectiveAt(context.evaluatedAt()))
            return decision(ApplicabilityStatus.PROFILE_UNAVAILABLE, Optional.of(selectedProfile.id()), context, "PROFILE_NOT_EFFECTIVE");
        if (context.domainScope().isEmpty())
            return decision(ApplicabilityStatus.INSUFFICIENT_CONTEXT, Optional.of(selectedProfile.id()), context, "DOMAIN_SCOPE_REQUIRED");
        if (context.jurisdiction().isEmpty())
            return decision(ApplicabilityStatus.INSUFFICIENT_CONTEXT, Optional.of(selectedProfile.id()), context, "JURISDICTION_REQUIRED");
        if (!selectedProfile.jurisdiction().equalsIgnoreCase(context.jurisdiction().orElseThrow()))
            return decision(ApplicabilityStatus.NOT_APPLICABLE, Optional.of(selectedProfile.id()), context, "PROFILE_JURISDICTION_MISMATCH");

        Map<PolicyVersionId, PolicyVersion> byId = policyVersions.stream()
                .collect(Collectors.toMap(PolicyVersion::id, Function.identity(), (left, right) -> {
                    throw new IllegalArgumentException("Duplicate policy version supplied: " + left.id());
                }));
        List<ProfilePolicyBinding> domainBindings = selectedProfile.policyBindings().stream()
                .filter(binding -> binding.domainScopes().contains(context.domainScope().orElseThrow()))
                .filter(binding -> !selectedProfile.excludedPolicyVersions().contains(binding.policyVersionId()))
                .toList();
        if (domainBindings.isEmpty())
            return decision(ApplicabilityStatus.NOT_APPLICABLE, Optional.of(selectedProfile.id()), context, "NO_BINDING_FOR_DOMAIN_SCOPE");

        List<String> missing = new ArrayList<>();
        List<PolicyVersionId> applicable = new ArrayList<>();
        for (ProfilePolicyBinding binding : domainBindings) {
            if (!binding.activities().isEmpty() && context.activity().isEmpty()) {
                missing.add("ACTIVITY_REQUIRED"); continue;
            }
            if (!binding.jurisdictions().isEmpty() && context.jurisdiction().isEmpty()) {
                missing.add("JURISDICTION_REQUIRED"); continue;
            }
            if (!binding.activities().isEmpty() && !binding.activities().contains(context.activity().orElseThrow())) continue;
            if (!binding.jurisdictions().isEmpty() && !binding.jurisdictions().contains(context.jurisdiction().orElseThrow())) continue;
            PolicyVersion policy = byId.get(binding.policyVersionId());
            if (policy != null && activeAt(policy, context.evaluatedAt())) applicable.add(policy.id());
        }
        if (!missing.isEmpty())
            return decision(ApplicabilityStatus.INSUFFICIENT_CONTEXT, Optional.of(selectedProfile.id()), context, missing.stream().distinct().toList());
        if (applicable.isEmpty())
            return decision(ApplicabilityStatus.NO_POLICY_FOUND, Optional.of(selectedProfile.id()), context, "NO_ACTIVE_PINNED_POLICY");
        return new ApplicabilityDecision(ApplicabilityStatus.APPLICABLE, Optional.of(selectedProfile.id()),
                applicable.stream().distinct().toList(), context, List.of("PINNED_POLICY_MATCH"), false);
    }
    private static boolean activeAt(PolicyVersion policy, Instant at) {
        if (policy.publishedAt().filter(published -> !at.isBefore(published)).isEmpty()) return false;
        if (at.isBefore(policy.effectiveFrom()) || policy.effectiveUntil().map(until -> !at.isBefore(until)).orElse(false))
            return false;
        if (policy.supersededAt().map(at::isBefore).orElse(true) == false) return false;
        if (policy.withdrawnAt().map(at::isBefore).orElse(true) == false) return false;
        return true;
    }
    private static ApplicabilityDecision decision(ApplicabilityStatus status, Optional<ShariaProfileVersionId> profileId,
            PolicyApplicabilityContext context, String reason) {
        return decision(status, profileId, context, List.of(reason));
    }
    private static ApplicabilityDecision decision(ApplicabilityStatus status, Optional<ShariaProfileVersionId> profileId,
            PolicyApplicabilityContext context, List<String> reasons) {
        return new ApplicabilityDecision(status, profileId, List.of(), context, reasons, false);
    }
}
