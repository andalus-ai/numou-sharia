package tech.kayys.numou.sharia.postgres;

import java.sql.PreparedStatement;
import java.util.concurrent.CompletionStage;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import tech.kayys.numou.sharia.application.port.*;
import tech.kayys.numou.sharia.domain.ShariaProfileVersion;

@ApplicationScoped
public class JdbcShariaProfileVersionStore implements ShariaProfileVersionStore {
    private final ObjectMapper mapper;

    @Inject
    public JdbcShariaProfileVersionStore(ObjectMapper mapper) {
        this.mapper = mapper;
    }

    @Override
    public CompletionStage<Void> append(
            ShariaExecutionScope scope, ShariaTransaction transaction, ShariaProfileVersion version) {
        if (!scope.ownerScope().equals(version.scope()))
            return java.util.concurrent.CompletableFuture.failedFuture(
                    new SecurityException("Profile owner scope does not match trusted execution scope"));
        if (version.status() != tech.kayys.numou.sharia.domain.ShariaProfileStatus.PUBLISHED
                && version.status() != tech.kayys.numou.sharia.domain.ShariaProfileStatus.WITHDRAWN)
            return java.util.concurrent.CompletableFuture.failedFuture(
                    new IllegalArgumentException("Only published or withdrawn immutable profile snapshots can be persisted"));
        if (scope.ownerScope().ownerReference().length() > 240 || version.jurisdiction().length() > 120)
            return java.util.concurrent.CompletableFuture.failedFuture(
                    new IllegalArgumentException("Profile scope or jurisdiction exceeds the persistence column limit"));
        return JdbcShariaProfileVersionRepository.requireTransaction(scope, transaction).submit(connection -> {
            String sql = """
                    INSERT INTO sharia_profile_version
                    (tenant_id, owner_scope_kind, owner_scope_ref, profile_version_id, profile_id, version_number,
                     status, jurisdiction, effective_from, effective_until, published_at, withdrawn_at, snapshot)
                    VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?::jsonb)
                    """;
            try (PreparedStatement statement = connection.prepareStatement(sql)) {
                statement.setObject(1, scope.tenantId().value());
                statement.setString(2, scope.ownerScope().kind().name());
                statement.setString(3, scope.ownerScope().ownerReference());
                statement.setString(4, version.id().value().toString());
                statement.setString(5, version.profileId().value().toString());
                statement.setInt(6, version.versionNumber());
                statement.setString(7, version.status().name());
                statement.setString(8, version.jurisdiction());
                statement.setTimestamp(9, java.sql.Timestamp.from(version.effectiveFrom()));
                statement.setTimestamp(10, version.effectiveUntil().map(java.sql.Timestamp::from).orElse(null));
                statement.setTimestamp(11, version.publishedAt().map(java.sql.Timestamp::from).orElse(null));
                statement.setTimestamp(12, version.withdrawnAt().map(java.sql.Timestamp::from).orElse(null));
                statement.setString(13, JdbcJson.write(mapper, version));
                statement.executeUpdate();
                return null;
            }
        });
    }
}
