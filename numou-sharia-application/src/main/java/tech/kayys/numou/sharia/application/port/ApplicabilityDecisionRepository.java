package tech.kayys.numou.sharia.application.port;

import java.util.concurrent.CompletionStage;
import tech.kayys.numou.sharia.domain.ApplicabilityDecision;

/** Append-only decision history, scoped by authenticated tenant and owner scope. */
public interface ApplicabilityDecisionRepository {
    CompletionStage<Void> append(ShariaExecutionScope scope, String decisionId, ApplicabilityDecision decision);
}
