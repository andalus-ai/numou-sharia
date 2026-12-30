package tech.kayys.numou.sharia.application.command;

import java.util.Objects;
import tech.kayys.numou.sharia.domain.PolicyDraftRevision;

public record SavePolicyDraftCommand(String idempotencyKey, int expectedPreviousRevision,
        PolicyDraftRevision revision) {
    public SavePolicyDraftCommand {
        Objects.requireNonNull(idempotencyKey, "idempotencyKey");
        if (idempotencyKey.isBlank() || idempotencyKey.length() > 240)
            throw new IllegalArgumentException("idempotencyKey must contain 1–240 characters");
        idempotencyKey = idempotencyKey.trim();
        if (expectedPreviousRevision < 0) throw new IllegalArgumentException("expectedPreviousRevision cannot be negative");
        Objects.requireNonNull(revision, "revision");
        if (revision.revisionNumber() != expectedPreviousRevision + 1)
            throw new IllegalArgumentException("revisionNumber must be exactly expectedPreviousRevision + 1");
    }
}
