package tech.kayys.numou.sharia.postgres;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.Objects;
import java.util.concurrent.CompletionStage;
import java.util.function.Supplier;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import tech.kayys.numou.sharia.application.port.*;
import tech.kayys.numou.sharia.domain.ApplicabilityDecision;

@ApplicationScoped
public class JdbcApplicabilityIdempotencyPort implements ApplicabilityIdempotencyPort {
    private final ObjectMapper mapper;

    @Inject
    public JdbcApplicabilityIdempotencyPort(ObjectMapper mapper) {
        this.mapper = mapper;
    }

    @Override
    public CompletionStage<ApplicabilityDecision> execute(ShariaExecutionScope scope, ShariaTransaction transaction,
            String key, String requestFingerprint, Supplier<CompletionStage<ApplicabilityDecision>> operation) {
        Objects.requireNonNull(key, "key");
        Objects.requireNonNull(requestFingerprint, "requestFingerprint");
        if (key.isBlank() || key.length() > 240)
            return java.util.concurrent.CompletableFuture.failedFuture(
                    new IllegalArgumentException("idempotency key must contain 1–240 characters"));
        if (scope.ownerScope().ownerReference().length() > 240)
            return java.util.concurrent.CompletableFuture.failedFuture(
                    new IllegalArgumentException("Sharia owner reference exceeds the persistence limit"));
        Objects.requireNonNull(operation, "operation");
        if (!requestFingerprint.matches("[0-9a-f]{64}"))
            return java.util.concurrent.CompletableFuture.failedFuture(
                    new IllegalArgumentException("requestFingerprint must be a lowercase SHA-256 hex digest"));
        JdbcShariaTransaction tx = JdbcShariaProfileVersionRepository.requireTransaction(scope, transaction);
        return tx.submit(connection -> {
            String insert = """
                    INSERT INTO sharia_idempotency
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
                statement.setString(5, requestFingerprint);
                inserted = statement.executeUpdate();
            }
            String select = """
                    SELECT request_fingerprint, state, result_snapshot
                    FROM sharia_idempotency
                    WHERE tenant_id = ? AND owner_scope_kind = ? AND owner_scope_ref = ? AND idempotency_key = ?
                    FOR UPDATE
                    """;
            try (PreparedStatement statement = connection.prepareStatement(select)) {
                statement.setObject(1, scope.tenantId().value());
                statement.setString(2, scope.ownerScope().kind().name());
                statement.setString(3, scope.ownerScope().ownerReference());
                statement.setString(4, key);
                try (ResultSet row = statement.executeQuery()) {
                    if (!row.next()) throw new IllegalStateException("Idempotency reservation disappeared inside transaction");
                    String storedFingerprint = row.getString("request_fingerprint").trim();
                    if (!storedFingerprint.equals(requestFingerprint))
                        throw new IdempotencyConflictException("Idempotency key was already used with a different request");
                    String state = row.getString("state");
                    if ("COMPLETED".equals(state))
                        return new Reservation(true, JdbcJson.read(mapper, row.getString("result_snapshot"), ApplicabilityDecision.class));
                    if (inserted != 1)
                        throw new IllegalStateException("A committed PROCESSING idempotency row violates atomic execution invariants");
                    return new Reservation(false, null);
                }
            }
        }).thenCompose(reservation -> {
            if (reservation.replayed()) return java.util.concurrent.CompletableFuture.completedFuture(reservation.result());
            return operation.get().thenCompose(result -> tx.submit(connection -> {
                String update = """
                        UPDATE sharia_idempotency
                        SET state = 'COMPLETED', result_snapshot = ?::jsonb, completed_at = CURRENT_TIMESTAMP
                        WHERE tenant_id = ? AND owner_scope_kind = ? AND owner_scope_ref = ?
                          AND idempotency_key = ? AND request_fingerprint = ? AND state = 'PROCESSING'
                        """;
                try (PreparedStatement statement = connection.prepareStatement(update)) {
                    statement.setString(1, JdbcJson.write(mapper, result));
                    statement.setObject(2, scope.tenantId().value());
                    statement.setString(3, scope.ownerScope().kind().name());
                    statement.setString(4, scope.ownerScope().ownerReference());
                    statement.setString(5, key);
                    statement.setString(6, requestFingerprint);
                    if (statement.executeUpdate() != 1)
                        throw new IllegalStateException("Idempotency completion did not update exactly one reservation");
                    return result;
                }
            }));
        });
    }

    private record Reservation(boolean replayed, ApplicabilityDecision result) {}
}
