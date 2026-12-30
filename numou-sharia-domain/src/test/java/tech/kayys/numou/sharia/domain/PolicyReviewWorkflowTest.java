package tech.kayys.numou.sharia.domain;

import static org.junit.jupiter.api.Assertions.*;

import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class PolicyReviewWorkflowTest {
    private static final Instant NOW = Instant.parse("2026-12-30T00:00:00Z");

    @Test
    void submissionRequiresExactRevisionAndSha256Digest() {
        UUID revision = UUID.randomUUID();
        var submission = new PolicyReviewSubmission(UUID.randomUUID(), revision, "a".repeat(64),
                NOW, "actor:submitter");
        assertEquals(revision, submission.revisionId());
        assertEquals("a".repeat(64), submission.contentDigest());
        assertThrows(IllegalArgumentException.class, () -> new PolicyReviewSubmission(
                UUID.randomUUID(), revision, "not-a-digest", NOW, "actor:submitter"));
    }

    @Test
    void reviewDecisionMustCarryAttributionAndExactRevisionDigest() {
        UUID submission = UUID.randomUUID();
        UUID revision = UUID.randomUUID();
        var decision = new PolicyReviewDecision(UUID.randomUUID(), submission, revision, "b".repeat(64),
                PolicyReviewDecision.ReviewOutcome.ACCEPTED, "actor:reviewer", "authority:board",
                "resolution:123", NOW, "Evidence and conditions reviewed.");
        assertEquals(PolicyReviewDecision.ReviewOutcome.ACCEPTED, decision.outcome());
        assertEquals(revision, decision.revisionId());
        assertThrows(IllegalArgumentException.class, () -> new PolicyReviewDecision(
                UUID.randomUUID(), submission, revision, "b".repeat(64),
                PolicyReviewDecision.ReviewOutcome.REJECTED, "actor:reviewer", "authority:board",
                "resolution:123", NOW, " "));
    }
}
