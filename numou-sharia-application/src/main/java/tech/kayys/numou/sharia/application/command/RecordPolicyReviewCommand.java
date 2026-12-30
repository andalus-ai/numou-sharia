package tech.kayys.numou.sharia.application.command;

import java.util.Objects;
import java.util.UUID;
import tech.kayys.numou.sharia.domain.PolicyReviewDecision;

public record RecordPolicyReviewCommand(String idempotencyKey, UUID submissionId,
        PolicyReviewDecision.ReviewOutcome outcome, String rationale) {
    public RecordPolicyReviewCommand {
        Objects.requireNonNull(idempotencyKey, "idempotencyKey");
        if (idempotencyKey.isBlank() || idempotencyKey.length() > 240)
            throw new IllegalArgumentException("idempotencyKey must contain 1–240 characters");
        idempotencyKey = idempotencyKey.trim();
        Objects.requireNonNull(submissionId, "submissionId");
        Objects.requireNonNull(outcome, "outcome");
        Objects.requireNonNull(rationale, "rationale");
        if (rationale.isBlank()) throw new IllegalArgumentException("rationale is required");
        rationale = rationale.trim();
    }
}
