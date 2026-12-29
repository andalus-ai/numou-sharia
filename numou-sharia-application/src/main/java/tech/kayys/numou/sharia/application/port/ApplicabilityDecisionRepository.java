package tech.kayys.numou.sharia.application.port;
import java.util.concurrent.CompletionStage;
import tech.kayys.numou.sharia.domain.ApplicabilityDecision;
import tech.kayys.numou.sharia.domain.ProfileScope;
/** Append-only decision history. Implementations must not update or replace prior decisions. */
public interface ApplicabilityDecisionRepository {
    CompletionStage<Void> append(ProfileScope scope, String decisionId, ApplicabilityDecision decision);
}
