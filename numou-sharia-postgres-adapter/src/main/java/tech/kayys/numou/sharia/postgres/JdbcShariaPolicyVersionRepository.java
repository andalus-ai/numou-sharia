package tech.kayys.numou.sharia.postgres;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletionStage;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import tech.kayys.numou.sharia.application.port.*;
import tech.kayys.numou.sharia.domain.PolicyVersion;
import tech.kayys.numou.sharia.domain.PolicyVersionId;

@ApplicationScoped
public class JdbcShariaPolicyVersionRepository implements ShariaPolicyVersionRepository {
    private final ObjectMapper mapper;

    @Inject
    public JdbcShariaPolicyVersionRepository(ObjectMapper mapper) { this.mapper = mapper; }

    @Override
    public CompletionStage<List<PolicyVersion>> findByIds(
            ShariaExecutionScope scope, ShariaTransaction transaction, List<PolicyVersionId> ids, Instant asOf) {
        if (ids.isEmpty()) return java.util.concurrent.CompletableFuture.completedFuture(List.of());
        List<PolicyVersionId> requested = List.copyOf(ids);
        String placeholders = String.join(",", java.util.Collections.nCopies(requested.size(), "?"));
        return JdbcShariaProfileVersionRepository.requireTransaction(scope, transaction).submit(connection -> {
            String sql = """
                    SELECT p.policy_version_id, p.snapshot
                    FROM sharia_policy_version p
                    WHERE p.tenant_id = ? AND p.owner_scope_kind = ? AND p.owner_scope_ref = ?
                      AND p.status = 'PUBLISHED' AND p.published_at <= ?
                      AND p.effective_from <= ? AND (p.effective_until IS NULL OR p.effective_until > ?)
                      AND p.policy_version_id IN (%s)
                      AND NOT EXISTS (
                        SELECT 1 FROM sharia_policy_lifecycle_event e
                        WHERE e.tenant_id = p.tenant_id AND e.owner_scope_kind = p.owner_scope_kind
                          AND e.owner_scope_ref = p.owner_scope_ref AND e.policy_version_id = p.policy_version_id
                          AND e.occurred_at <= ?)
                    """.formatted(placeholders);
            try (PreparedStatement statement = connection.prepareStatement(sql)) {
                int index = 1;
                statement.setObject(index++, scope.tenantId().value());
                statement.setString(index++, scope.ownerScope().kind().name());
                statement.setString(index++, scope.ownerScope().ownerReference());
                statement.setTimestamp(index++, java.sql.Timestamp.from(asOf));
                statement.setTimestamp(index++, java.sql.Timestamp.from(asOf));
                statement.setTimestamp(index++, java.sql.Timestamp.from(asOf));
                for (PolicyVersionId id : requested) statement.setObject(index++, id.value());
                statement.setTimestamp(index, java.sql.Timestamp.from(asOf));
                List<PolicyVersion> found = new ArrayList<>();
                try (ResultSet rows = statement.executeQuery()) {
                    while (rows.next()) {
                        PolicyVersion policy = JdbcJson.read(mapper, rows.getString("snapshot"), PolicyVersion.class);
                        if (!policy.id().value().toString().equals(rows.getObject("policy_version_id").toString()))
                            throw new IllegalStateException("Policy snapshot identity does not match its persistence key");
                        found.add(policy);
                    }
                }
                return List.copyOf(found);
            }
        });
    }
}
