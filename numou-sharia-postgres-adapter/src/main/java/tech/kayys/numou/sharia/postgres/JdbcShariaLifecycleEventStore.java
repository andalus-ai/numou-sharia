package tech.kayys.numou.sharia.postgres;

import java.sql.PreparedStatement;
import java.util.concurrent.CompletionStage;
import jakarta.enterprise.context.ApplicationScoped;
import tech.kayys.numou.sharia.application.port.*;

@ApplicationScoped
public class JdbcShariaLifecycleEventStore implements ShariaLifecycleEventStore {
    @Override
    public CompletionStage<Void> appendPolicyEvent(ShariaExecutionScope scope, ShariaTransaction transaction,
            PolicyLifecycleEvent event) {
        return JdbcShariaProfileVersionRepository.requireTransaction(scope, transaction).submit(connection -> {
            String sql = """
                    INSERT INTO sharia_policy_lifecycle_event
                    (tenant_id, owner_scope_kind, owner_scope_ref, policy_version_id, event_type, occurred_at,
                     authority_reference, decision_reference, successor_policy_version_id)
                    VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)
                    """;
            try (PreparedStatement statement = connection.prepareStatement(sql)) {
                statement.setObject(1, scope.tenantId().value());
                statement.setString(2, scope.ownerScope().kind().name());
                statement.setString(3, scope.ownerScope().ownerReference());
                statement.setObject(4, event.policyVersionId().value());
                statement.setString(5, event.type().name());
                statement.setTimestamp(6, java.sql.Timestamp.from(event.occurredAt()));
                statement.setString(7, event.authorityReference());
                statement.setString(8, event.decisionReference());
                statement.setObject(9, event.successorVersionId().map(id -> id.value()).orElse(null));
                statement.executeUpdate();
                return null;
            }
        });
    }

    @Override
    public CompletionStage<Void> appendProfileEvent(ShariaExecutionScope scope, ShariaTransaction transaction,
            ProfileLifecycleEvent event) {
        return JdbcShariaProfileVersionRepository.requireTransaction(scope, transaction).submit(connection -> {
            String sql = """
                    INSERT INTO sharia_profile_lifecycle_event
                    (tenant_id, owner_scope_kind, owner_scope_ref, profile_version_id, event_type, occurred_at,
                     authority_reference, decision_reference)
                    VALUES (?, ?, ?, ?, ?, ?, ?, ?)
                    """;
            try (PreparedStatement statement = connection.prepareStatement(sql)) {
                statement.setObject(1, scope.tenantId().value());
                statement.setString(2, scope.ownerScope().kind().name());
                statement.setString(3, scope.ownerScope().ownerReference());
                statement.setObject(4, event.profileVersionId().value());
                statement.setString(5, event.type().name());
                statement.setTimestamp(6, java.sql.Timestamp.from(event.occurredAt()));
                statement.setString(7, event.authorityReference());
                statement.setString(8, event.decisionReference());
                statement.executeUpdate();
                return null;
            }
        });
    }
}
