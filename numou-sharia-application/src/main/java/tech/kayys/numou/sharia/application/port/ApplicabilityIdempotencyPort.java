package tech.kayys.numou.sharia.application.port;

import java.util.concurrent.CompletionStage;
import java.util.function.Supplier;
import tech.kayys.numou.sharia.domain.ApplicabilityDecision;

/**
 * Durable idempotency protocol executed inside the caller's ShariaUnitOfWork.
 * Reservation, operation writes and completion must share one database transaction.
 * A fingerprint mismatch fails; a completed matching key replays its stored result.
 */
public interface ApplicabilityIdempotencyPort {
    CompletionStage<ApplicabilityDecision> execute(ShariaExecutionScope scope, String key, String requestFingerprint,
            Supplier<CompletionStage<ApplicabilityDecision>> operation);
}
