package tech.kayys.numou.sharia.postgres;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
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
    public JdbcShariaPolicyVersionRepository(ObjectMapper mapper) {
        this.mapper = mapper;
    }

    @Override
    public CompletionStage<List<PolicyVersion>> findByIds(
            ShariaExecutionScope scope, ShariaTransaction transaction, List<PolicyVersionId> ids) {
        if (ids.isEmpty()) return java.util.concurrent.CompletableFuture.completedFuture(List.of());
        List<PolicyVersionId> requested = List.copyOf(ids);
        String placeholders = String.join(",", java.util.Collections.nCopies(requested.size(), "?"));
        return JdbcShariaProfileVersionRepository.requireTransaction(scope, transaction).submit(connection -> {
            String sql = "SELECT policy_version_id, snapshot FROM sharia_policy_version "
                    + "WHERE tenant_id = ? AND owner_scope_kind = ? AND owner_scope_ref = ? "
                    + "AND policy_version_id IN (" + placeholders + ")";
            try (PreparedStatement statement = connection.prepareStatement(sql)) {
                int index = 1;
                statement.setObject(index++, scope.tenantId().value());
                statement.setString(index++, scope.ownerScope().kind().name());
                statement.setString(index++, scope.ownerScope().ownerReference());
                for (PolicyVersionId id : requested) statement.setObject(index++, id.value());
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
