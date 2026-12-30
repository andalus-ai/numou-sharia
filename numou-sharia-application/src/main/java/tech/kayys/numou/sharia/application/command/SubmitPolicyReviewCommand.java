package tech.kayys.numou.sharia.application.command;

import java.util.Objects;
import java.util.UUID;

public record SubmitPolicyReviewCommand(String idempotencyKey, UUID revisionId) {
    public SubmitPolicyReviewCommand {
        Objects.requireNonNull(idempotencyKey, "idempotencyKey");
        if (idempotencyKey.isBlank() || idempotencyKey.length() > 240)
            throw new IllegalArgumentException("idempotencyKey must contain 1–240 characters");
        idempotencyKey = idempotencyKey.trim();
        Objects.requireNonNull(revisionId, "revisionId");
    }
}
