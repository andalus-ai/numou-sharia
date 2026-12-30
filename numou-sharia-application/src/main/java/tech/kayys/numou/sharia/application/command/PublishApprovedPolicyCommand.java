package tech.kayys.numou.sharia.application.command;

import java.util.Objects;
import java.util.UUID;

public record PublishApprovedPolicyCommand(String idempotencyKey, UUID revisionId) {
    public PublishApprovedPolicyCommand {
        if (idempotencyKey == null || idempotencyKey.isBlank())
            throw new IllegalArgumentException("idempotencyKey is required");
        idempotencyKey = idempotencyKey.trim();
        Objects.requireNonNull(revisionId, "revisionId");
    }
}
