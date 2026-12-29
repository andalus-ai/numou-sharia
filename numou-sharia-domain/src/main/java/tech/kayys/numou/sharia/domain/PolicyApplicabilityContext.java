package tech.kayys.numou.sharia.domain;
import java.time.Instant;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
public record PolicyApplicabilityContext(
        ProfileScope scope,
        Optional<String> domainScope,
        Optional<String> activity,
        Optional<String> jurisdiction,
        Instant evaluatedAt,
        Map<String, String> attributes) {
    public PolicyApplicabilityContext {
        Objects.requireNonNull(scope, "scope");
        domainScope = normalize(domainScope, "domainScope");
        activity = normalize(activity, "activity");
        jurisdiction = normalize(jurisdiction, "jurisdiction");
        Objects.requireNonNull(evaluatedAt, "evaluatedAt");
        attributes = Map.copyOf(Objects.requireNonNull(attributes, "attributes"));
        attributes.forEach((key, value) -> {
            if (key == null || key.isBlank() || value == null)
                throw new IllegalArgumentException("Context attributes require non-blank keys and non-null values");
        });
    }
    private static Optional<String> normalize(Optional<String> value, String name) {
        Objects.requireNonNull(value, name);
        return value.map(v -> {
            if (v.isBlank()) throw new IllegalArgumentException(name + " must not be blank when supplied");
            return v.trim().toLowerCase(java.util.Locale.ROOT);
        });
    }
}
