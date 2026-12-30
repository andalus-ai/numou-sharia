package tech.kayys.numou.sharia.postgres;

import java.sql.Connection;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.atomic.AtomicBoolean;
import tech.kayys.numou.sharia.application.port.ShariaTransaction;
import tech.kayys.numou.sharia.application.port.ShariaExecutionScope;

/**
 * Connection capability bound to a dedicated serial executor. Every JDBC operation, including
 * commit and rollback, is dispatched to the same executor; no ThreadLocal or connection escapes.
 */
public final class JdbcShariaTransaction implements ShariaTransaction {
    @FunctionalInterface
    interface SqlWork<T> {
        T apply(Connection connection) throws Exception;
    }

    private final ExecutorService executor;
    private final ShariaExecutionScope scope;
    private final AtomicBoolean active = new AtomicBoolean(true);
    private volatile Connection connection;

    JdbcShariaTransaction(ExecutorService executor, ShariaExecutionScope scope) {
        this.executor = Objects.requireNonNull(executor);
        this.scope = Objects.requireNonNull(scope);
    }

    boolean matches(ShariaExecutionScope candidate) {
        return scope.equals(candidate);
    }

    void bind(Connection connection) {
        if (this.connection != null) throw new IllegalStateException("Transaction connection already bound");
        this.connection = Objects.requireNonNull(connection);
    }

    boolean isActive() {
        return active.get();
    }

    void deactivate() {
        active.set(false);
    }

    <T> CompletionStage<T> submit(SqlWork<T> work) {
        Objects.requireNonNull(work, "work");
        if (!active.get()) return CompletableFuture.failedFuture(new IllegalStateException("Sharia transaction is closed"));
        CompletableFuture<T> result = new CompletableFuture<>();
        try {
            executor.execute(() -> {
                if (!active.get()) {
                    result.completeExceptionally(new IllegalStateException("Sharia transaction is closed"));
                    return;
                }
                try {
                    result.complete(work.apply(Objects.requireNonNull(connection, "transaction connection")));
                } catch (Throwable failure) {
                    result.completeExceptionally(failure);
                }
            });
        } catch (RejectedExecutionException rejected) {
            result.completeExceptionally(new IllegalStateException("Sharia transaction executor is closed", rejected));
        }
        return result;
    }

    void finish(Runnable action) {
        executor.execute(action);
    }
}
