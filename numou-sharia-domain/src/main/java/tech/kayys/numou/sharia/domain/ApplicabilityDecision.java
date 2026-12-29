package tech.kayys.numou.sharia.domain;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
public record ApplicabilityDecision(
        ApplicabilityStatus status,
        Optional<ShariaProfileVersionId> profileVersionId,
        List<PolicyVersionId> applicablePolicyVersions,
        PolicyApplicabilityContext contextSnapshot,
        List<String> reasonCodes,
        boolean humanReviewRequired) {
    public ApplicabilityDecision {
        Objects.requireNonNull(status, "status");
        profileVersionId = Objects.requireNonNull(profileVersionId, "profileVersionId");
        applicablePolicyVersions = List.copyOf(Objects.requireNonNull(applicablePolicyVersions, "applicablePolicyVersions"));
        Objects.requireNonNull(contextSnapshot, "contextSnapshot");
        reasonCodes = List.copyOf(Objects.requireNonNull(reasonCodes, "reasonCodes"));
        if (status != ApplicabilityStatus.APPLICABLE && !applicablePolicyVersions.isEmpty())
            throw new IllegalArgumentException("Only an applicable decision may select policy versions");
        if (status == ApplicabilityStatus.APPLICABLE && applicablePolicyVersions.isEmpty())
            throw new IllegalArgumentException("Applicable decision must select at least one policy version");
        if (reasonCodes.isEmpty()) throw new IllegalArgumentException("Decision must explain its outcome");
    }
}
