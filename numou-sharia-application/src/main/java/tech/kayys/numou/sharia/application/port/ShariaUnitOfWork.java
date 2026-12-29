package tech.kayys.numou.sharia.application.port;

import java.util.concurrent.CompletionStage;
import java.util.function.Supplier;

/**
 * Tenant-bound transaction boundary. The adapter must establish PostgreSQL RLS tenant context
 * before invoking work and keep idempotency reservation/completion, decision and audit writes atomic.
 */
@FunctionalInterface
public interface ShariaUnitOfWork {
    <T> CompletionStage<T> execute(ShariaExecutionScope scope, Supplier<CompletionStage<T>> work);
}
