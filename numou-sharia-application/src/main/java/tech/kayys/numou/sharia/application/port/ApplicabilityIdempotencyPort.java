package tech.kayys.numou.sharia.application.port;
import java.util.concurrent.CompletionStage;
import java.util.function.Supplier;
import tech.kayys.numou.sharia.domain.ApplicabilityDecision;
import tech.kayys.numou.sharia.domain.ProfileScope;
/** Durable idempotency boundary. Reusing a key with a different fingerprint must fail. */
public interface ApplicabilityIdempotencyPort {
    CompletionStage<ApplicabilityDecision> execute(ProfileScope scope, String key, String requestFingerprint,
            Supplier<CompletionStage<ApplicabilityDecision>> operation);
}
