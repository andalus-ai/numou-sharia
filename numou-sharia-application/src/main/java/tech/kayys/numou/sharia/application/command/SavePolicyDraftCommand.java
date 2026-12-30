package tech.kayys.numou.sharia.application.command;

import java.util.Objects;
import tech.kayys.numou.sharia.domain.PolicyVersion;

public record SavePolicyDraftCommand(String idempotencyKey, int expectedPreviousRevision,
        PolicyVersion policyVersion) {
    public SavePolicyDraftCommand {
        Objects.requireNonNull(idempotencyKey, "idempotencyKey");
        if (idempotencyKey.isBlank() || idempotencyKey.length() > 240)
            throw new IllegalArgumentException("idempotencyKey must contain 1–240 characters");
        idempotencyKey = idempotencyKey.trim();
        if (expectedPreviousRevision < 0) throw new IllegalArgumentException("expectedPreviousRevision cannot be negative");
        Objects.requireNonNull(policyVersion, "policyVersion");
        if (policyVersion.status() != tech.kayys.numou.sharia.domain.PolicyStatus.DRAFT)
            throw new IllegalArgumentException("Only DRAFT policy versions can be saved as draft revisions");
    }
}
