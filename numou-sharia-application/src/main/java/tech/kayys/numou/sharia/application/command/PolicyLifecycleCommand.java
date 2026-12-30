package tech.kayys.numou.sharia.application.command;

import java.util.Objects;
import java.util.Optional;
import tech.kayys.numou.sharia.domain.PolicyVersionId;

/** Caller supplies version references and an idempotency key, never tenant or authority identity. */
public record PolicyLifecycleCommand(String idempotencyKey, PolicyVersionId policyVersionId,
        Action action, Optional<PolicyVersionId> successorVersionId) {
    public PolicyLifecycleCommand {
        idempotencyKey = required(idempotencyKey, "idempotencyKey");
        Objects.requireNonNull(policyVersionId, "policyVersionId");
        Objects.requireNonNull(action, "action");
        successorVersionId = Objects.requireNonNull(successorVersionId, "successorVersionId");
        if ((action == Action.SUPERSEDE) != successorVersionId.isPresent())
            throw new IllegalArgumentException("Only supersession requires a successor version");
        if (successorVersionId.filter(policyVersionId::equals).isPresent())
            throw new IllegalArgumentException("A policy version cannot supersede itself");
    }
    public enum Action { WITHDRAW, SUPERSEDE }
    private static String required(String value, String name) {
        Objects.requireNonNull(value, name);
        if (value.isBlank()) throw new IllegalArgumentException(name + " must not be blank");
        return value.trim();
    }
}
