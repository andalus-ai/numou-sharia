package tech.kayys.numou.sharia.postgres;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletionStage;
import jakarta.enterprise.context.ApplicationScoped;
import tech.kayys.numou.sharia.application.port.PolicyApprovalWorkflowStore;
import tech.kayys.numou.sharia.application.port.ShariaExecutionScope;
import tech.kayys.numou.sharia.application.port.ShariaTransaction;
import tech.kayys.numou.sharia.domain.PolicyApproval;
import tech.kayys.numou.sharia.domain.PolicyFormalApproval;

@ApplicationScoped
public class JdbcPolicyApprovalWorkflowStore implements PolicyApprovalWorkflowStore {
    @Override
    public CompletionStage<Void> appendApproval(ShariaExecutionScope scope, ShariaTransaction transaction,
            PolicyFormalApproval approval) {
        return JdbcShariaProfileVersionRepository.requireTransaction(scope, transaction).submit(connection -> {
            try (PreparedStatement statement = connection.prepareStatement("""
                    INSERT INTO sharia_policy_formal_approval
                    (tenant_id, owner_scope_kind, owner_scope_ref, approval_id, revision_id, content_digest,
                     authority_reference, decision_reference, approver_reference, approved_at, recorded_at)
                    VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                    """)) {
                bindScope(statement, scope);
                statement.setObject(4, approval.approvalId());
                statement.setObject(5, approval.revisionId());
                statement.setString(6, approval.contentDigest());
                statement.setString(7, approval.decision().authorityReference());
                statement.setString(8, approval.decision().decisionReference());
                statement.setString(9, approval.approverReference());
                statement.setTimestamp(10, java.sql.Timestamp.from(approval.decision().approvedAt()));
                statement.setTimestamp(11, java.sql.Timestamp.from(approval.recordedAt()));
                statement.executeUpdate();
                return null;
            }
        });
    }

    @Override
    public CompletionStage<Optional<PolicyFormalApproval>> findApproval(ShariaExecutionScope scope,
            ShariaTransaction transaction, UUID revisionId) {
        return JdbcShariaProfileVersionRepository.requireTransaction(scope, transaction).submit(connection -> {
            try (PreparedStatement statement = connection.prepareStatement("""
                    SELECT approval_id, content_digest, authority_reference, decision_reference,
                           approver_reference, approved_at, recorded_at
                    FROM sharia_policy_formal_approval
                    WHERE tenant_id = ? AND owner_scope_kind = ? AND owner_scope_ref = ? AND revision_id = ?
                    """)) {
                bindScope(statement, scope);
                statement.setObject(4, revisionId);
                try (ResultSet row = statement.executeQuery()) {
                    if (!row.next()) return Optional.empty();
                    var approvedAt = row.getTimestamp("approved_at").toInstant();
                    var recordedAt = row.getTimestamp("recorded_at").toInstant();
                    var decision = new PolicyApproval(row.getString("authority_reference"),
                            row.getString("decision_reference"), approvedAt);
                    return Optional.of(new PolicyFormalApproval(row.getObject("approval_id", UUID.class),
                            revisionId, row.getString("content_digest").trim(), decision,
                            row.getString("approver_reference"), recordedAt));
                }
            }
        });
    }

    private static void bindScope(PreparedStatement statement, ShariaExecutionScope scope)
            throws java.sql.SQLException {
        statement.setObject(1, scope.tenantId().value());
        statement.setString(2, scope.ownerScope().kind().name());
        statement.setString(3, scope.ownerScope().ownerReference());
    }
}
