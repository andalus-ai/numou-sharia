package tech.kayys.numou.sharia.domain;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/** Formal approval pinned to one immutable draft revision and its exact content digest. */
public record PolicyFormalApproval(
        UUID approvalId, UUID revisionId, String contentDigest, PolicyApproval decision,
        String approverReference, Instant recordedAt) {
    public PolicyFormalApproval {
        Objects.requireNonNull(approvalId, "approvalId");
        Objects.requireNonNull(revisionId, "revisionId");
        if (contentDigest == null || !contentDigest.matches("[0-9a-f]{64}"))
            throw new IllegalArgumentException("contentDigest must be SHA-256 hex");
        Objects.requireNonNull(decision, "decision");
        if (approverReference == null || approverReference.isBlank())
            throw new IllegalArgumentException("approverReference is required");
        approverReference = approverReference.trim();
        Objects.requireNonNull(recordedAt, "recordedAt");
        if (!recordedAt.equals(decision.approvedAt()))
            throw new IllegalArgumentException("Formal approval and policy decision timestamps must match");
    }
}
