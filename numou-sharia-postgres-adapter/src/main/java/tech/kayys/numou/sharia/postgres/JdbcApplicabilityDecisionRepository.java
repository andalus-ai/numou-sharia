package tech.kayys.numou.sharia.postgres;

import java.sql.PreparedStatement;
import java.util.List;
import java.util.concurrent.CompletionStage;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import tech.kayys.numou.sharia.application.port.*;
import tech.kayys.numou.sharia.domain.ApplicabilityDecision;

@ApplicationScoped
public class JdbcApplicabilityDecisionRepository implements ApplicabilityDecisionRepository {
    private final ObjectMapper mapper;

    @Inject
    public JdbcApplicabilityDecisionRepository(ObjectMapper mapper) {
        this.mapper = mapper;
    }

    @Override
    public CompletionStage<Void> append(
            ShariaExecutionScope scope, ShariaTransaction transaction, String decisionId, ApplicabilityDecision decision) {
        return JdbcShariaProfileVersionRepository.requireTransaction(scope, transaction).submit(connection -> {
            String sql = """
                    INSERT INTO sharia_applicability_decision
                    (tenant_id, decision_id, owner_scope_kind, owner_scope_ref, status, profile_version_id,
                     policy_version_refs, context_snapshot, reason_codes, human_review_required, decided_at)
                    VALUES (?, ?, ?, ?, ?, ?, ?::jsonb, ?::jsonb, ?::jsonb, ?, ?)
                    """;
            try (PreparedStatement statement = connection.prepareStatement(sql)) {
                statement.setObject(1, scope.tenantId().value());
                statement.setString(2, decisionId);
                statement.setString(3, scope.ownerScope().kind().name());
                statement.setString(4, scope.ownerScope().ownerReference());
                statement.setString(5, decision.status().name());
                statement.setString(6, decision.profileVersionId().map(id -> id.value().toString()).orElse(null));
                statement.setString(7, JdbcJson.write(mapper,
                        decision.applicablePolicyVersions().stream().map(id -> id.value().toString()).toList()));
                statement.setString(8, JdbcJson.write(mapper, decision.contextSnapshot()));
                statement.setString(9, JdbcJson.write(mapper, decision.reasonCodes()));
                statement.setBoolean(10, decision.humanReviewRequired());
                statement.setTimestamp(11, java.sql.Timestamp.from(decision.contextSnapshot().evaluatedAt()));
                statement.executeUpdate();
                return null;
            }
        });
    }
}
