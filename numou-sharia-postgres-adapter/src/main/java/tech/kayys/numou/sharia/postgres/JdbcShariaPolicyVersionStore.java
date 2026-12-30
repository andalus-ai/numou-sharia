package tech.kayys.numou.sharia.postgres;

import java.sql.PreparedStatement;
import java.util.concurrent.CompletionStage;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import tech.kayys.numou.sharia.application.port.*;
import tech.kayys.numou.sharia.domain.PolicyVersion;

@ApplicationScoped
public class JdbcShariaPolicyVersionStore implements ShariaPolicyVersionStore {
    private final ObjectMapper mapper;

    @Inject
    public JdbcShariaPolicyVersionStore(ObjectMapper mapper) {
        this.mapper = mapper;
    }

    @Override
    public CompletionStage<Void> append(ShariaExecutionScope scope, ShariaTransaction transaction, PolicyVersion version) {
        if (version.status() != tech.kayys.numou.sharia.domain.PolicyStatus.PUBLISHED
                && version.status() != tech.kayys.numou.sharia.domain.PolicyStatus.SUPERSEDED
                && version.status() != tech.kayys.numou.sharia.domain.PolicyStatus.WITHDRAWN)
            return java.util.concurrent.CompletableFuture.failedFuture(
                    new IllegalArgumentException("Only published or terminal immutable policy snapshots can be persisted"));
        if (scope.ownerScope().ownerReference().length() > 240 || version.domainScope().length() > 240)
            return java.util.concurrent.CompletableFuture.failedFuture(
                    new IllegalArgumentException("Policy scope or domain exceeds the persistence column limit"));
        return JdbcShariaProfileVersionRepository.requireTransaction(scope, transaction).submit(connection -> {
            String sql = """
                    INSERT INTO sharia_policy_version
                    (tenant_id, owner_scope_kind, owner_scope_ref, policy_version_id, policy_id, version_number,
                     status, domain_scope, effective_from, effective_until, published_at, superseded_at, withdrawn_at, snapshot)
                    VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?::jsonb)
                    """;
            try (PreparedStatement statement = connection.prepareStatement(sql)) {
                statement.setObject(1, scope.tenantId().value());
                statement.setString(2, scope.ownerScope().kind().name());
                statement.setString(3, scope.ownerScope().ownerReference());
                statement.setObject(4, version.id().value());
                statement.setObject(5, version.policyId().value());
                statement.setInt(6, version.versionNumber());
                statement.setString(7, version.status().name());
                statement.setString(8, version.domainScope());
                statement.setTimestamp(9, java.sql.Timestamp.from(version.effectiveFrom()));
                statement.setTimestamp(10, version.effectiveUntil().map(java.sql.Timestamp::from).orElse(null));
                statement.setTimestamp(11, version.publishedAt().map(java.sql.Timestamp::from).orElse(null));
                statement.setTimestamp(12, version.supersededAt().map(java.sql.Timestamp::from).orElse(null));
                statement.setTimestamp(13, version.withdrawnAt().map(java.sql.Timestamp::from).orElse(null));
                statement.setString(14, JdbcJson.write(mapper, version));
                statement.executeUpdate();
                return null;
            }
        });
    }
}
