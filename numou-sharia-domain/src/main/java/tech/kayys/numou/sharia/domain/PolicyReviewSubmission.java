package tech.kayys.numou.sharia.domain;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/** Immutable submission of one exact policy draft revision for qualified review. */
public record PolicyReviewSubmission(UUID submissionId, UUID revisionId, String contentDigest,
        Instant submittedAt, String submittedBy) {
    public PolicyReviewSubmission {
        Objects.requireNonNull(submissionId, "submissionId");
        Objects.requireNonNull(revisionId, "revisionId");
        contentDigest = digest(contentDigest);
        Objects.requireNonNull(submittedAt, "submittedAt");
        submittedBy = required(submittedBy, "submittedBy");
    }
    private static String digest(String value) {
        Objects.requireNonNull(value, "contentDigest");
        if (!value.matches("[0-9a-f]{64}")) throw new IllegalArgumentException("contentDigest must be lowercase SHA-256 hex");
        return value;
    }
    private static String required(String value, String name) {
        Objects.requireNonNull(value, name);
        if (value.isBlank()) throw new IllegalArgumentException(name + " must not be blank");
        return value.trim();
    }
}
