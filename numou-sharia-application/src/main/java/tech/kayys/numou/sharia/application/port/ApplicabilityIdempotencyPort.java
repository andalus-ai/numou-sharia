package tech.kayys.numou.sharia.application.port;

import java.util.concurrent.CompletionStage;
import java.util.function.Supplier;
import tech.kayys.numou.sharia.domain.ApplicabilityDecision;

public interface ApplicabilityIdempotencyPort {
    CompletionStage<ApplicabilityDecision> execute(ShariaExecutionScope scope, ShariaTransaction transaction,
            String key, String requestFingerprint, Supplier<CompletionStage<ApplicabilityDecision>> operation);
}
