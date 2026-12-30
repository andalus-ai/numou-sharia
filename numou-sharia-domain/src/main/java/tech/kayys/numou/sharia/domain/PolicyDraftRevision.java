package tech.kayys.numou.sharia.domain;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/** Immutable, append-only content revision for a policy still in draft preparation. */
public record PolicyDraftRevision(
        UUID revisionId, PolicyVersion policyVersion, int revisionNumber, Instant recordedAt, String recordedBy) {
    public PolicyDraftRevision {
        Objects.requireNonNull(revisionId, "revisionId");
        Objects.requireNonNull(policyVersion, "policyVersion");
        if (policyVersion.status() != PolicyStatus.DRAFT)
            throw new IllegalArgumentException("A draft revision must contain a DRAFT policy version");
        if (revisionNumber < 1) throw new IllegalArgumentException("revisionNumber must be positive");
        Objects.requireNonNull(recordedAt, "recordedAt");
        recordedBy = required(recordedBy, "recordedBy");
    }
    private static String required(String value, String name) {
        Objects.requireNonNull(value, name);
        if (value.isBlank()) throw new IllegalArgumentException(name + " must not be blank");
        return value.trim();
    }
}
