package tech.kayys.numou.sharia.application.port;

import java.util.concurrent.CompletionStage;
import tech.kayys.numou.sharia.domain.ApplicabilityDecision;

public interface ApplicabilityDecisionRepository {
    CompletionStage<Void> append(
            ShariaExecutionScope scope, ShariaTransaction transaction, String decisionId, ApplicabilityDecision decision);
}
