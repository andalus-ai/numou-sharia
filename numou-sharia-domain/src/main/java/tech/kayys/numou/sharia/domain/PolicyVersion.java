package tech.kayys.numou.sharia.domain;

import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

public record PolicyVersion(
        PolicyVersionId id,
        PolicyId policyId,
        int versionNumber,
        String title,
        String domainScope,
        String policyStatement,
        List<PolicyRule> rules,
        List<StandardVersionId> standardReferences,
        List<StandardClauseId> standardClauseReferences,
        List<OpinionId> opinionReferences,
        List<SourceCitation> sourceCitations,
        PolicyStatus status,
        Optional<PolicyApproval> approval,
        Instant effectiveFrom,
        Optional<Instant> effectiveUntil,
        Optional<Instant> publishedAt,
        Optional<PolicyVersionId> supersedesVersionId,
        Optional<PolicyVersionId> supersededByVersionId,
        Optional<Instant> supersededAt,
        Optional<Instant> withdrawnAt) {

    public PolicyVersion {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(policyId, "policyId");
        if (versionNumber < 1) throw new IllegalArgumentException("versionNumber must be positive");
        title = text(title, "title");
        domainScope = text(domainScope, "domainScope");
        policyStatement = text(policyStatement, "policyStatement");
        rules = List.copyOf(Objects.requireNonNull(rules, "rules"));
        if (rules.isEmpty()) throw new IllegalArgumentException("A policy version must contain at least one rule");
        if (rules.stream().map(PolicyRule::ruleReference).distinct().count() != rules.size())
            throw new IllegalArgumentException("Policy rule references must be unique within a version");
        standardReferences = List.copyOf(Objects.requireNonNull(standardReferences, "standardReferences"));
        standardClauseReferences = List.copyOf(Objects.requireNonNull(standardClauseReferences, "standardClauseReferences"));
        opinionReferences = List.copyOf(Objects.requireNonNull(opinionReferences, "opinionReferences"));
        sourceCitations = List.copyOf(Objects.requireNonNull(sourceCitations, "sourceCitations"));
        if (standardReferences.isEmpty() && opinionReferences.isEmpty() && sourceCitations.isEmpty())
            throw new IllegalArgumentException("A policy version must cite at least one standard, scholarly opinion or source");
        if (!standardClauseReferences.isEmpty() && standardReferences.isEmpty())
            throw new IllegalArgumentException("Standard clause references require a pinned standard version");
        Objects.requireNonNull(status, "status");
        approval = Objects.requireNonNull(approval, "approval");
        Objects.requireNonNull(effectiveFrom, "effectiveFrom");
        effectiveUntil = Objects.requireNonNull(effectiveUntil, "effectiveUntil");
        publishedAt = Objects.requireNonNull(publishedAt, "publishedAt");
        supersedesVersionId = Objects.requireNonNull(supersedesVersionId, "supersedesVersionId");
        supersededByVersionId = Objects.requireNonNull(supersededByVersionId, "supersededByVersionId");
        supersededAt = Objects.requireNonNull(supersededAt, "supersededAt");
        withdrawnAt = Objects.requireNonNull(withdrawnAt, "withdrawnAt");

        if (effectiveUntil.filter(t -> !t.isAfter(effectiveFrom)).isPresent())
            throw new IllegalArgumentException("effectiveUntil must be after effectiveFrom");
        if ((supersedesVersionId.isPresent() && supersedesVersionId.orElseThrow().equals(id))
                || (supersededByVersionId.isPresent() && supersededByVersionId.orElseThrow().equals(id)))
            throw new IllegalArgumentException("A policy version cannot reference itself");
        if (publishedAt.isPresent() && approval.isPresent()
                && publishedAt.orElseThrow().isBefore(approval.orElseThrow().approvedAt()))
            throw new IllegalArgumentException("Publication cannot predate approval");

        switch (status) {
            case DRAFT, IN_REVIEW -> {
                if (approval.isPresent() || publishedAt.isPresent() || supersededAt.isPresent() || withdrawnAt.isPresent())
                    throw new IllegalArgumentException("Draft/review policy cannot carry approval or terminal lifecycle metadata");
                if (supersededByVersionId.isPresent())
                    throw new IllegalArgumentException("Draft/review policy cannot have a successor");
            }
            case APPROVED -> {
                if (approval.isEmpty() || publishedAt.isPresent() || supersededAt.isPresent() || withdrawnAt.isPresent())
                    throw new IllegalArgumentException("Approved policy requires approval and cannot carry publication/terminal metadata");
            }
            case PUBLISHED -> {
                if (approval.isEmpty() || publishedAt.isEmpty() || supersededAt.isPresent()
                        || withdrawnAt.isPresent() || supersededByVersionId.isPresent())
                    throw new IllegalArgumentException("Published policy requires approval/publication and no terminal metadata");
            }
            case SUPERSEDED -> {
                if (approval.isEmpty() || publishedAt.isEmpty() || supersededByVersionId.isEmpty()
                        || supersededAt.isEmpty() || withdrawnAt.isPresent())
                    throw new IllegalArgumentException("Superseded policy requires approval, publication, successor and supersession time");
                if (supersededAt.orElseThrow().isBefore(publishedAt.orElseThrow()))
                    throw new IllegalArgumentException("Supersession cannot predate publication");
            }
            case WITHDRAWN -> {
                if (approval.isEmpty() || publishedAt.isEmpty() || withdrawnAt.isEmpty()
                        || supersededAt.isPresent() || supersededByVersionId.isPresent())
                    throw new IllegalArgumentException("Withdrawn policy requires approval, publication and withdrawal time");
                if (withdrawnAt.orElseThrow().isBefore(publishedAt.orElseThrow()))
                    throw new IllegalArgumentException("Withdrawal cannot predate publication");
            }
        }
    }

    public PolicyVersion submitForReview() {
        requireStatus(PolicyStatus.DRAFT);
        return copy(PolicyStatus.IN_REVIEW, approval, publishedAt, supersededByVersionId, supersededAt, withdrawnAt);
    }

    public PolicyVersion approve(PolicyApproval decision) {
        requireStatus(PolicyStatus.IN_REVIEW);
        Objects.requireNonNull(decision, "decision");
        return copy(PolicyStatus.APPROVED, Optional.of(decision), publishedAt, supersededByVersionId, supersededAt, withdrawnAt);
    }

    public PolicyVersion publish(Instant at) {
        requireStatus(PolicyStatus.APPROVED);
        Objects.requireNonNull(at, "at");
        if (at.isBefore(approval.orElseThrow().approvedAt()))
            throw new IllegalArgumentException("Publication cannot predate approval");
        return copy(PolicyStatus.PUBLISHED, approval, Optional.of(at), supersededByVersionId, supersededAt, withdrawnAt);
    }

    public PolicyVersion supersedeBy(PolicyVersionId successor, Instant at) {
        requireStatus(PolicyStatus.PUBLISHED);
        Objects.requireNonNull(successor, "successor");
        Objects.requireNonNull(at, "at");
        if (successor.equals(id)) throw new IllegalArgumentException("A policy version cannot supersede itself");
        if (at.isBefore(publishedAt.orElseThrow()))
            throw new IllegalArgumentException("Supersession cannot predate publication");
        return copy(PolicyStatus.SUPERSEDED, approval, publishedAt, Optional.of(successor), Optional.of(at), withdrawnAt);
    }

    public PolicyVersion withdraw(Instant at) {
        requireStatus(PolicyStatus.PUBLISHED);
        Objects.requireNonNull(at, "at");
        if (at.isBefore(publishedAt.orElseThrow()))
            throw new IllegalArgumentException("Withdrawal cannot predate publication");
        return copy(PolicyStatus.WITHDRAWN, approval, publishedAt, supersededByVersionId, supersededAt, Optional.of(at));
    }

    private PolicyVersion copy(PolicyStatus next, Optional<PolicyApproval> nextApproval,
                               Optional<Instant> nextPublished, Optional<PolicyVersionId> successor,
                               Optional<Instant> nextSupersededAt, Optional<Instant> nextWithdrawnAt) {
        return new PolicyVersion(id, policyId, versionNumber, title, domainScope, policyStatement, rules,
                standardReferences, standardClauseReferences, opinionReferences, sourceCitations, next,
                nextApproval, effectiveFrom, effectiveUntil, nextPublished, supersedesVersionId, successor,
                nextSupersededAt, nextWithdrawnAt);
    }

    private void requireStatus(PolicyStatus expected) {
        if (status != expected) throw new IllegalStateException("Expected policy status " + expected + " but was " + status);
    }

    private static String text(String value, String name) {
        Objects.requireNonNull(value, name);
        if (value.isBlank()) throw new IllegalArgumentException(name + " must not be blank");
        return value.trim();
    }
}
