package tech.kayys.numou.sharia.postgres;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.time.Instant;
import java.util.Optional;
import java.util.concurrent.CompletionStage;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import tech.kayys.numou.sharia.application.port.*;
import tech.kayys.numou.sharia.domain.ShariaProfileVersion;

@ApplicationScoped
public class JdbcShariaProfileVersionRepository implements ShariaProfileVersionRepository {
    private final ObjectMapper mapper;

    @Inject
    public JdbcShariaProfileVersionRepository(ObjectMapper mapper) {
        this.mapper = mapper;
    }

    @Override
    public CompletionStage<Optional<ShariaProfileVersion>> findEffective(
            ShariaExecutionScope scope, ShariaTransaction transaction, java.util.Optional<String> jurisdiction, Instant at) {
        JdbcShariaTransaction tx = requireTransaction(scope, transaction);
        return tx.submit(connection -> {
            String sql = """
                    SELECT snapshot
                    FROM sharia_profile_version
                    WHERE tenant_id = ? AND owner_scope_kind = ? AND owner_scope_ref = ?
                      AND status IN ('PUBLISHED', 'WITHDRAWN')
                      AND published_at <= ? AND effective_from <= ?
                      AND (effective_until IS NULL OR effective_until > ?)
                      AND (withdrawn_at IS NULL OR withdrawn_at > ?)
                      AND (? IS NULL OR lower(jurisdiction) = lower(?))
                    ORDER BY effective_from DESC, version_number DESC
                    LIMIT 2
                    """;
            try (PreparedStatement statement = connection.prepareStatement(sql)) {
                statement.setObject(1, scope.tenantId().value());
                statement.setString(2, scope.ownerScope().kind().name());
                statement.setString(3, scope.ownerScope().ownerReference());
                statement.setTimestamp(4, java.sql.Timestamp.from(at));
                statement.setTimestamp(5, java.sql.Timestamp.from(at));
                statement.setTimestamp(6, java.sql.Timestamp.from(at));
                statement.setTimestamp(7, java.sql.Timestamp.from(at));
                statement.setString(8, jurisdiction.orElse(null));
                statement.setString(9, jurisdiction.orElse(null));
                try (ResultSet rows = statement.executeQuery()) {
                    if (!rows.next()) return Optional.empty();
                    ShariaProfileVersion selected = JdbcJson.read(mapper, rows.getString("snapshot"), ShariaProfileVersion.class);
                    if (!selected.scope().equals(scope.ownerScope()))
                        throw new SecurityException("Persisted Sharia profile owner scope does not match trusted scope");
                    if (rows.next())
                        throw new IllegalStateException("Multiple effective Sharia profiles exist for this owner scope; resolve jurisdiction/profile selection explicitly");
                    return Optional.of(selected);
                }
            }
        });
    }

    static JdbcShariaTransaction requireTransaction(ShariaExecutionScope scope, ShariaTransaction transaction) {
        if (!(transaction instanceof JdbcShariaTransaction jdbc) || !jdbc.isActive() || !jdbc.matches(scope))
            throw new IllegalArgumentException("An active JdbcShariaTransaction is required");
        return jdbc;
    }
}
