package tech.kayys.numou.sharia.domain;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;
public record ProfilePolicyBinding(
        PolicyVersionId policyVersionId,
        Set<String> domainScopes,
        Set<String> activities,
        Set<String> jurisdictions) {
    public ProfilePolicyBinding {
        Objects.requireNonNull(policyVersionId, "policyVersionId");
        domainScopes = normalize(domainScopes, "domainScopes");
        if (domainScopes.isEmpty()) throw new IllegalArgumentException("At least one domain scope is required");
        activities = normalize(activities, "activities");
        jurisdictions = normalize(jurisdictions, "jurisdictions");
    }
    private static Set<String> normalize(Set<String> values, String name) {
        Objects.requireNonNull(values, name);
        return values.stream().map(v -> {
            Objects.requireNonNull(v, name + " entry");
            if (v.isBlank()) throw new IllegalArgumentException(name + " entries must not be blank");
            return v.trim().toLowerCase(Locale.ROOT);
        }).collect(Collectors.toUnmodifiableSet());
    }
}
