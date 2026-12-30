package tech.kayys.numou.sharia.postgres;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.Objects;
import java.util.concurrent.CompletionStage;
import java.util.function.Supplier;
import jakarta.enterprise.context.ApplicationScoped;
import tech.kayys.numou.sharia.application.port.*;

@ApplicationScoped
public class JdbcShariaAdministrationIdempotencyPort implements ShariaAdministrationIdempotencyPort {
    @Override
    public CompletionStage<Void> execute(ShariaExecutionScope scope, ShariaTransaction transaction,
            String key, String fingerprint, Supplier<CompletionStage<Void>> operation) {
        Objects.requireNonNull(operation, "operation");
        if (key == null || key.isBlank() || key.length() > 240)
            return java.util.concurrent.CompletableFuture.failedFuture(new IllegalArgumentException("idempotency key must contain 1–240 characters"));
        if (scope.ownerScope().ownerReference().length() > 240)
            return java.util.concurrent.CompletableFuture.failedFuture(new IllegalArgumentException("owner reference exceeds 240 characters"));
        if (fingerprint == null || !fingerprint.matches("[0-9a-f]{64}"))
            return java.util.concurrent.CompletableFuture.failedFuture(new IllegalArgumentException("fingerprint must be SHA-256 hex"));
        JdbcShariaTransaction tx = JdbcShariaProfileVersionRepository.requireTransaction(scope, transaction);
        return tx.submit(connection -> {
            String insert = """
                    INSERT INTO sharia_admin_idempotency
                    (tenant_id, owner_scope_kind, owner_scope_ref, idempotency_key, request_fingerprint, state)
                    VALUES (?, ?, ?, ?, ?, 'PROCESSING')
                    ON CONFLICT (tenant_id, owner_scope_kind, owner_scope_ref, idempotency_key) DO NOTHING
                    """;
            int inserted;
            try (PreparedStatement statement = connection.prepareStatement(insert)) {
                statement.setObject(1, scope.tenantId().value());
                statement.setString(2, scope.ownerScope().kind().name());
                statement.setString(3, scope.ownerScope().ownerReference());
                statement.setString(4, key);
                statement.setString(5, fingerprint);
                inserted = statement.executeUpdate();
            }
            try (PreparedStatement statement = connection.prepareStatement("""
                    SELECT request_fingerprint, state FROM sharia_admin_idempotency
                    WHERE tenant_id = ? AND owner_scope_kind = ? AND owner_scope_ref = ? AND idempotency_key = ?
                    FOR UPDATE
                    """)) {
                statement.setObject(1, scope.tenantId().value());
                statement.setString(2, scope.ownerScope().kind().name());
                statement.setString(3, scope.ownerScope().ownerReference());
                statement.setString(4, key);
                try (ResultSet row = statement.executeQuery()) {
                    if (!row.next()) throw new IllegalStateException("Administrative idempotency reservation disappeared");
                    if (!fingerprint.equals(row.getString("request_fingerprint").trim()))
                        throw new IdempotencyConflictException("Administrative idempotency key reused with a different request");
                    if ("COMPLETED".equals(row.getString("state"))) return true;
                    if (inserted != 1)
                        throw new IllegalStateException("Committed PROCESSING administrative idempotency row violates atomicity");
                    return false;
                }
            }
        }).thenCompose(replayed -> {
            if (replayed) return java.util.concurrent.CompletableFuture.completedFuture(null);
            return operation.get().thenCompose(ignored -> tx.submit(connection -> {
                try (PreparedStatement statement = connection.prepareStatement("""
                        UPDATE sharia_admin_idempotency SET state = 'COMPLETED', completed_at = CURRENT_TIMESTAMP
                        WHERE tenant_id = ? AND owner_scope_kind = ? AND owner_scope_ref = ?
                          AND idempotency_key = ? AND request_fingerprint = ? AND state = 'PROCESSING'
                        """)) {
                    statement.setObject(1, scope.tenantId().value());
                    statement.setString(2, scope.ownerScope().kind().name());
                    statement.setString(3, scope.ownerScope().ownerReference());
                    statement.setString(4, key);
                    statement.setString(5, fingerprint);
                    if (statement.executeUpdate() != 1)
                        throw new IllegalStateException("Administrative idempotency completion did not update one reservation");
                    return null;
                }
            }));
        });
    }
}
