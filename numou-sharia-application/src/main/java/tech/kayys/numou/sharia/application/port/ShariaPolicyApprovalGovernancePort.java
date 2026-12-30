package tech.kayys.numou.sharia.application.port;

import java.util.UUID;
import java.util.concurrent.CompletionStage;

/**
 * Host-governed approval eligibility. The host evaluates its configured quorum,
 * reviewer outcomes, separation-of-duties and authority rules; this module does not
 * impose one universal scholarly governance model.
 */
@FunctionalInterface
public interface ShariaPolicyApprovalGovernancePort {
    CompletionStage<ApprovalEligibility> evaluate(ShariaExecutionScope scope, String policyReference,
            UUID revisionId, String contentDigest, String approverReference);

    record ApprovalEligibility(boolean eligible, String reasonCode) {
        public ApprovalEligibility {
            if (reasonCode == null || reasonCode.isBlank())
                throw new IllegalArgumentException("reasonCode is required");
            reasonCode = reasonCode.trim();
        }
    }
}
