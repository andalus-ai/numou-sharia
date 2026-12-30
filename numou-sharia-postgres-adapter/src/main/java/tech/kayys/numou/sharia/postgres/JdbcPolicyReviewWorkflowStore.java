package tech.kayys.numou.sharia.postgres;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletionStage;
import jakarta.enterprise.context.ApplicationScoped;
import tech.kayys.numou.sharia.application.port.*;
import tech.kayys.numou.sharia.domain.PolicyReviewDecision;
import tech.kayys.numou.sharia.domain.PolicyReviewSubmission;

@ApplicationScoped
public class JdbcPolicyReviewWorkflowStore implements PolicyReviewWorkflowStore {
    @Override
    public CompletionStage<Void> appendSubmission(ShariaExecutionScope scope, ShariaTransaction transaction,
            PolicyReviewSubmission submission) {
        return JdbcShariaProfileVersionRepository.requireTransaction(scope, transaction).submit(connection -> {
            try (PreparedStatement statement = connection.prepareStatement("""
                    INSERT INTO sharia_policy_review_submission
                    (tenant_id, owner_scope_kind, owner_scope_ref, submission_id, revision_id,
                     content_digest, submitted_at, submitted_by)
                    VALUES (?, ?, ?, ?, ?, ?, ?, ?)
                    """)) {
                bindScope(statement, scope);
                statement.setObject(4, submission.submissionId());
                statement.setObject(5, submission.revisionId());
                statement.setString(6, submission.contentDigest());
                statement.setTimestamp(7, java.sql.Timestamp.from(submission.submittedAt()));
                statement.setString(8, submission.submittedBy());
                statement.executeUpdate();
                return null;
            }
        });
    }

    @Override
    public CompletionStage<Optional<PolicyReviewSubmission>> findSubmission(
            ShariaExecutionScope scope, ShariaTransaction transaction, UUID submissionId) {
        return JdbcShariaProfileVersionRepository.requireTransaction(scope, transaction).submit(connection -> {
            try (PreparedStatement statement = connection.prepareStatement("""
                    SELECT revision_id, content_digest, submitted_at, submitted_by
                    FROM sharia_policy_review_submission
                    WHERE tenant_id = ? AND owner_scope_kind = ? AND owner_scope_ref = ? AND submission_id = ?
                    """)) {
                bindScope(statement, scope);
                statement.setObject(4, submissionId);
                try (ResultSet row = statement.executeQuery()) {
                    if (!row.next()) return Optional.empty();
                    return Optional.of(new PolicyReviewSubmission(submissionId, row.getObject(1, UUID.class),
                            row.getString(2), row.getTimestamp(3).toInstant(), row.getString(4)));
                }
            }
        });
    }

    @Override
    public CompletionStage<Void> appendDecision(ShariaExecutionScope scope, ShariaTransaction transaction,
            PolicyReviewDecision decision) {
        return JdbcShariaProfileVersionRepository.requireTransaction(scope, transaction).submit(connection -> {
            try (PreparedStatement statement = connection.prepareStatement("""
                    INSERT INTO sharia_policy_review_decision
                    (tenant_id, owner_scope_kind, owner_scope_ref, decision_id, submission_id, revision_id,
                     content_digest, outcome, reviewer_reference, authority_reference, resolution_reference,
                     decided_at, rationale)
                    VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                    """)) {
                bindScope(statement, scope);
                statement.setObject(4, decision.decisionId());
                statement.setObject(5, decision.submissionId());
                statement.setObject(6, decision.revisionId());
                statement.setString(7, decision.contentDigest());
                statement.setString(8, decision.outcome().name());
                statement.setString(9, decision.reviewerReference());
                statement.setString(10, decision.authorityReference());
                statement.setString(11, decision.resolutionReference());
                statement.setTimestamp(12, java.sql.Timestamp.from(decision.decidedAt()));
                statement.setString(13, decision.rationale());
                statement.executeUpdate();
                return null;
            }
        });
    }

    private static void bindScope(PreparedStatement statement, ShariaExecutionScope scope) throws java.sql.SQLException {
        statement.setObject(1, scope.tenantId().value());
        statement.setString(2, scope.ownerScope().kind().name());
        statement.setString(3, scope.ownerScope().ownerReference());
    }
}
