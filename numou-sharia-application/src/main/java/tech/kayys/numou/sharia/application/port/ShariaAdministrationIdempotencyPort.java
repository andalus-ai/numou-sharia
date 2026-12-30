package tech.kayys.numou.sharia.application.port;

import java.util.concurrent.CompletionStage;
import java.util.function.Supplier;

/** Atomic idempotency for administrative commands; reservation and effects share the same transaction. */
public interface ShariaAdministrationIdempotencyPort {
    CompletionStage<Void> execute(ShariaExecutionScope scope, ShariaTransaction transaction,
            String key, String requestFingerprint, Supplier<CompletionStage<Void>> operation);
}
