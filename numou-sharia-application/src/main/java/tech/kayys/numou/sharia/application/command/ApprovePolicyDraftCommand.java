package tech.kayys.numou.sharia.application.command;

import java.util.Objects;
import java.util.UUID;

/** Tenant and actor are intentionally resolved by trusted host ports, not command data. */
public record ApprovePolicyDraftCommand(String idempotencyKey, UUID revisionId) {
    public ApprovePolicyDraftCommand {
        if (idempotencyKey == null || idempotencyKey.isBlank())
            throw new IllegalArgumentException("idempotencyKey is required");
        idempotencyKey = idempotencyKey.trim();
        Objects.requireNonNull(revisionId, "revisionId");
    }
}
