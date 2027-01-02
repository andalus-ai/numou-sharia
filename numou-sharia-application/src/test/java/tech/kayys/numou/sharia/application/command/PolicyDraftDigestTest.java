package tech.kayys.numou.sharia.application.command;

import static org.junit.jupiter.api.Assertions.*;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import tech.kayys.numou.sharia.domain.*;

class PolicyDraftDigestTest {
    private static final Instant EFFECTIVE = Instant.parse("2027-01-01T00:00:00Z");

    @Test
    void producesRepeatableVersionedSha256AndAcceptsLegacyEvidence() {
        PolicyVersion policy = draft("A statement", List.of(
                new PolicyRule("R1", PolicyRuleKind.REQUIRED, "Must do", List.of()),
                new PolicyRule("R2", PolicyRuleKind.CONDITIONAL, "May do", List.of("Condition A"))));

        String first = PolicyDraftDigest.of(policy);

        assertEquals(64, first.length());
        assertTrue(first.matches("[0-9a-f]{64}"));
        assertEquals(first, PolicyDraftDigest.of(policy));
        assertEquals("numou-sharia-policy-draft:v1", PolicyDraftDigest.FORMAT);
        assertTrue(PolicyDraftDigest.matches(policy, first));
        assertTrue(PolicyDraftDigest.matches(policy, PolicyDraftDigest.legacyOf(policy)));
    }

    @Test
    void bindsPolicyContentAndAuthoredRuleOrderIntoDigest() {
        PolicyVersion original = draft("A statement", List.of(
                new PolicyRule("R1", PolicyRuleKind.REQUIRED, "Must do", List.of()),
                new PolicyRule("R2", PolicyRuleKind.CONDITIONAL, "May do", List.of("Condition A"))));
        PolicyVersion changedStatement = copy(original, "A changed statement", original.rules(),
                original.sourceCitations());
        PolicyVersion reorderedRules = copy(original, "A statement",
                List.of(original.rules().get(1), original.rules().get(0)), original.sourceCitations());

        assertNotEquals(PolicyDraftDigest.of(original), PolicyDraftDigest.of(changedStatement));
        assertNotEquals(PolicyDraftDigest.of(original), PolicyDraftDigest.of(reorderedRules));
        assertFalse(PolicyDraftDigest.matches(changedStatement, PolicyDraftDigest.of(original)));
    }

    @Test
    void bindsSourceCitationLocatorAndNote() {
        PolicyVersion base = draft("A statement", List.of(
                new PolicyRule("R1", PolicyRuleKind.REQUIRED, "Must do", List.of())));
        SourceCitation citation = new SourceCitation(KnowledgeSourceId.newId(), SourceVersionId.newId(),
                "chapter:2/page:8", Optional.of("Primary reference"));
        PolicyVersion withCitation = copy(base, base.policyStatement(), base.rules(), List.of(citation));
        PolicyVersion changedCitation = copy(base, base.policyStatement(), base.rules(),
                List.of(new SourceCitation(citation.sourceId(), citation.sourceVersionId(),
                        "chapter:2/page:9", citation.note())));

        assertNotEquals(PolicyDraftDigest.of(withCitation), PolicyDraftDigest.of(changedCitation));
    }

    private static PolicyVersion copy(PolicyVersion base, String statement, List<PolicyRule> rules,
            List<SourceCitation> citations) {
        return new PolicyVersion(base.id(), base.policyId(), base.versionNumber(), base.title(), base.domainScope(),
                statement, rules, base.standardReferences(), base.standardClauseReferences(), base.opinionReferences(),
                citations, base.status(), base.approval(), base.effectiveFrom(), base.effectiveUntil(),
                base.publishedAt(), base.supersedesVersionId(), base.supersededByVersionId(),
                base.supersededAt(), base.withdrawnAt());
    }

    private static PolicyVersion draft(String statement, List<PolicyRule> rules) {
        return new PolicyVersion(PolicyVersionId.newId(), PolicyId.newId(), 1, "Policy title",
                "syirkah.mudharabah", statement, rules, List.of(StandardVersionId.newId()),
                List.of(StandardClauseId.newId()), List.of(OpinionId.newId()), List.of(), PolicyStatus.DRAFT,
                Optional.empty(), EFFECTIVE, Optional.empty(), Optional.empty(), Optional.empty(),
                Optional.empty(), Optional.empty(), Optional.empty());
    }
}
