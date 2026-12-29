package tech.kayys.numou.sharia.application.command;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
/** No tenant identifier is accepted here: scope is resolved from trusted execution context. */
public record EvaluateApplicabilityCommand(String idempotencyKey, Optional<String> domainScope,
        Optional<String> activity, Optional<String> jurisdiction, Map<String, String> attributes) {
    public EvaluateApplicabilityCommand {
        if (idempotencyKey == null || idempotencyKey.isBlank()) throw new IllegalArgumentException("idempotencyKey is required");
        idempotencyKey = idempotencyKey.trim();
        domainScope = Objects.requireNonNull(domainScope, "domainScope");
        activity = Objects.requireNonNull(activity, "activity");
        jurisdiction = Objects.requireNonNull(jurisdiction, "jurisdiction");
        attributes = Map.copyOf(Objects.requireNonNull(attributes, "attributes"));
    }
}
