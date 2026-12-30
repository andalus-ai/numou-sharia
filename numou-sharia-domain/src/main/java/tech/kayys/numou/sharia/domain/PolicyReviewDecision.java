package tech.kayys.numou.sharia.domain;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/** Append-only reviewer recommendation bound to the exact submitted revision digest. */
public record PolicyReviewDecision(UUID decisionId, UUID submissionId, UUID revisionId, String contentDigest,
        ReviewOutcome outcome, String reviewerReference, String authorityReference, String resolutionReference,
        Instant decidedAt, String rationale) {
    public enum ReviewOutcome { ACCEPTED, CHANGES_REQUESTED, REJECTED }
    public PolicyReviewDecision {
        Objects.requireNonNull(decisionId, "decisionId");
        Objects.requireNonNull(submissionId, "submissionId");
        Objects.requireNonNull(revisionId, "revisionId");
        Objects.requireNonNull(contentDigest, "contentDigest");
        if (!contentDigest.matches("[0-9a-f]{64}")) throw new IllegalArgumentException("contentDigest must be SHA-256 hex");
        Objects.requireNonNull(outcome, "outcome");
        reviewerReference = required(reviewerReference, "reviewerReference");
        authorityReference = required(authorityReference, "authorityReference");
        resolutionReference = required(resolutionReference, "resolutionReference");
        Objects.requireNonNull(decidedAt, "decidedAt");
        rationale = required(rationale, "rationale");
    }
    private static String required(String value, String name) {
        Objects.requireNonNull(value, name);
        if (value.isBlank()) throw new IllegalArgumentException(name + " must not be blank");
        return value.trim();
    }
}
