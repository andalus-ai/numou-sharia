package tech.kayys.numou.sharia.application.port;

import java.util.concurrent.CompletionStage;
import java.util.function.Function;

/** Tenant-bound transaction boundary. The opaque transaction is passed explicitly; no ThreadLocal context is used. */
@FunctionalInterface
public interface ShariaUnitOfWork {
    <T> CompletionStage<T> execute(ShariaExecutionScope scope,
            Function<ShariaTransaction, CompletionStage<T>> work);
}
