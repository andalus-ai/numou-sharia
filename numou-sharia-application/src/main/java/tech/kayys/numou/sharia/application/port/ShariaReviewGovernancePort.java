package tech.kayys.numou.sharia.application.port;

import java.util.concurrent.CompletionStage;

/** Host governance policy decides whether reviewer independence from the draft author is mandatory. */
@FunctionalInterface
public interface ShariaReviewGovernancePort {
    CompletionStage<Boolean> requiresIndependentReviewer(ShariaExecutionScope scope, String policyReference);
}
