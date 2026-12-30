package tech.kayys.numou.sharia.application.command;

import java.util.Objects;
import tech.kayys.numou.sharia.domain.ShariaProfileVersionId;

public record ProfileWithdrawalCommand(String idempotencyKey, ShariaProfileVersionId profileVersionId,
        String jurisdiction) {
    public ProfileWithdrawalCommand {
        Objects.requireNonNull(idempotencyKey, "idempotencyKey");
        if (idempotencyKey.isBlank()) throw new IllegalArgumentException("idempotencyKey is required");
        idempotencyKey = idempotencyKey.trim();
        Objects.requireNonNull(profileVersionId, "profileVersionId");
        Objects.requireNonNull(jurisdiction, "jurisdiction");
        if (jurisdiction.isBlank()) throw new IllegalArgumentException("jurisdiction is required");
        jurisdiction = jurisdiction.trim();
    }
}
