package tech.kayys.numou.sharia.postgres;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Function;
import javax.sql.DataSource;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import tech.kayys.numou.sharia.application.port.ShariaExecutionScope;
import tech.kayys.numou.sharia.application.port.ShariaTransaction;
import tech.kayys.numou.sharia.application.port.ShariaUnitOfWork;

/** JDBC unit of work with transaction-local tenant RLS context and serialized connection access. */
@ApplicationScoped
public class JdbcShariaUnitOfWork implements ShariaUnitOfWork {
    private final DataSource dataSource;

    @Inject
    public JdbcShariaUnitOfWork(DataSource dataSource) {
        this.dataSource = Objects.requireNonNull(dataSource);
    }

    @Override
    public <T> CompletionStage<T> execute(ShariaExecutionScope scope,
            Function<ShariaTransaction, CompletionStage<T>> work) {
        Objects.requireNonNull(scope, "scope");
        Objects.requireNonNull(work, "work");
        ExecutorService executor = Executors.newSingleThreadExecutor(runnable -> {
            Thread thread = new Thread(runnable, "sharia-jdbc-transaction");
            thread.setDaemon(true);
            return thread;
        });
        CompletableFuture<T> result = new CompletableFuture<>();
        JdbcShariaTransaction transaction = new JdbcShariaTransaction(executor);
        executor.execute(() -> {
            try {
                Connection connection = dataSource.getConnection();
                connection.setAutoCommit(false);
                transaction.bind(connection);
                try (PreparedStatement statement = connection.prepareStatement(
                        "SELECT set_config('app.tenant_id', ?, true)")) {
                    statement.setString(1, scope.tenantId().value().toString());
                    statement.execute();
                }
                CompletionStage<T> operation = Objects.requireNonNull(work.apply(transaction), "work result");
                operation.whenComplete((value, failure) -> transaction.finish(() -> finish(
                        connection, transaction, executor, result, value, failure)));
            } catch (Throwable failure) {
                rollbackAndClose(transaction, executor, result, failure);
            }
        });
        return result;
    }

    private static <T> void finish(Connection connection, JdbcShariaTransaction transaction,
            ExecutorService executor, CompletableFuture<T> result, T value, Throwable failure) {
        try {
            if (failure == null) connection.commit();
            else connection.rollback();
            if (failure == null) result.complete(value);
            else result.completeExceptionally(unwrap(failure));
        } catch (Throwable completionFailure) {
            if (failure != null) completionFailure.addSuppressed(unwrap(failure));
            try { connection.rollback(); } catch (Throwable rollbackFailure) {
                completionFailure.addSuppressed(rollbackFailure);
            }
            result.completeExceptionally(completionFailure);
        } finally {
            transaction.deactivate();
            try { connection.close(); } catch (Throwable closeFailure) {
                if (!result.isCompletedExceptionally()) result.completeExceptionally(closeFailure);
            }
            executor.shutdown();
        }
    }

    private static <T> void rollbackAndClose(JdbcShariaTransaction transaction, ExecutorService executor,
            CompletableFuture<T> result, Throwable failure) {
        transaction.finish(() -> {
            transaction.deactivate();
            result.completeExceptionally(failure);
            executor.shutdown();
        });
    }

    private static Throwable unwrap(Throwable failure) {
        if ((failure instanceof java.util.concurrent.CompletionException
                || failure instanceof java.util.concurrent.ExecutionException) && failure.getCause() != null)
            return failure.getCause();
        return failure;
    }
}
