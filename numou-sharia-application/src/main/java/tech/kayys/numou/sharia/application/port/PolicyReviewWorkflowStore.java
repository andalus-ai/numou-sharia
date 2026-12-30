package tech.kayys.numou.sharia.application.port;

import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletionStage;
import tech.kayys.numou.sharia.domain.PolicyReviewDecision;
import tech.kayys.numou.sharia.domain.PolicyReviewSubmission;

public interface PolicyReviewWorkflowStore {
    CompletionStage<Void> appendSubmission(ShariaExecutionScope scope, ShariaTransaction transaction,
            PolicyReviewSubmission submission);
    CompletionStage<Optional<PolicyReviewSubmission>> findSubmission(ShariaExecutionScope scope,
            ShariaTransaction transaction, UUID submissionId);
    CompletionStage<Void> appendDecision(ShariaExecutionScope scope, ShariaTransaction transaction,
            PolicyReviewDecision decision);
}
