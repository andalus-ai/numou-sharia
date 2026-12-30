package tech.kayys.numou.sharia.postgres;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletionStage;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import tech.kayys.numou.sharia.application.port.*;
import tech.kayys.numou.sharia.domain.PolicyDraftRevision;
import tech.kayys.numou.sharia.domain.PolicyId;

@ApplicationScoped
public class JdbcPolicyDraftRevisionStore implements PolicyDraftRevisionStore {
    private final ObjectMapper mapper;
    @Inject
    public JdbcPolicyDraftRevisionStore(ObjectMapper mapper) { this.mapper = mapper; }

    @Override
    public CompletionStage<Integer> latestRevision(ShariaExecutionScope scope, ShariaTransaction transaction, PolicyId policyId) {
        return JdbcShariaProfileVersionRepository.requireTransaction(scope, transaction).submit(connection -> {
            try (PreparedStatement statement = connection.prepareStatement("""
                    SELECT COALESCE(MAX(revision_number), 0) FROM sharia_policy_draft_revision
                    WHERE tenant_id = ? AND owner_scope_kind = ? AND owner_scope_ref = ? AND policy_id = ?
                    """)) {
                bindScope(statement, scope); statement.setObject(4, policyId.value());
                try (ResultSet row = statement.executeQuery()) { row.next(); return row.getInt(1); }
            }
        });
    }

    @Override
    public CompletionStage<Void> append(ShariaExecutionScope scope, ShariaTransaction transaction,
            PolicyDraftRevision revision, int expectedPreviousRevision) {
        var version = revision.policyVersion();
        if (scope.ownerScope().ownerReference().length() > 240 || version.domainScope().length() > 240)
            return java.util.concurrent.CompletableFuture.failedFuture(
                    new IllegalArgumentException("Policy scope or domain exceeds the persistence column limit"));
        return JdbcShariaProfileVersionRepository.requireTransaction(scope, transaction).submit(connection -> {
            String lockKey = scope.tenantId().value() + "|" + scope.ownerScope().kind().name()
                    + "|" + scope.ownerScope().ownerReference() + "|" + version.policyId().value();
            try (PreparedStatement lock = connection.prepareStatement("SELECT pg_advisory_xact_lock(hashtextextended(?, 0))")) {
                lock.setString(1, lockKey);
                lock.execute();
            }
            int latest;
            try (PreparedStatement statement = connection.prepareStatement("""
                    SELECT COALESCE(MAX(revision_number), 0) FROM sharia_policy_draft_revision
                    WHERE tenant_id = ? AND owner_scope_kind = ? AND owner_scope_ref = ? AND policy_id = ?
                    """)) {
                bindScope(statement, scope); statement.setObject(4, version.policyId().value());
                try (ResultSet row = statement.executeQuery()) { row.next(); latest = row.getInt(1); }
            }
            if (latest != expectedPreviousRevision)
                throw new IllegalStateException("Policy draft revision conflict: expected "
                        + expectedPreviousRevision + " but latest is " + latest);
            try (PreparedStatement statement = connection.prepareStatement("""
                    INSERT INTO sharia_policy_draft_revision
                    (tenant_id, owner_scope_kind, owner_scope_ref, revision_id, policy_id, policy_version_id,
                     revision_number, domain_scope, recorded_at, recorded_by, snapshot)
                    VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?::jsonb)
                    """)) {
                bindScope(statement, scope);
                statement.setObject(4, revision.revisionId());
                statement.setObject(5, version.policyId().value());
                statement.setObject(6, version.id().value());
                statement.setInt(7, revision.revisionNumber());
                statement.setString(8, version.domainScope());
                statement.setTimestamp(9, java.sql.Timestamp.from(revision.recordedAt()));
                statement.setString(10, revision.recordedBy());
                statement.setString(11, JdbcJson.write(mapper, revision));
                statement.executeUpdate(); return null;
            }
        });
    }

    @Override
    public CompletionStage<Optional<PolicyDraftRevision>> findByRevisionId(
            ShariaExecutionScope scope, ShariaTransaction transaction, UUID revisionId) {
        return JdbcShariaProfileVersionRepository.requireTransaction(scope, transaction).submit(connection -> {
            try (PreparedStatement statement = connection.prepareStatement("""
                    SELECT snapshot FROM sharia_policy_draft_revision
                    WHERE tenant_id = ? AND owner_scope_kind = ? AND owner_scope_ref = ? AND revision_id = ?
                    """)) {
                bindScope(statement, scope);
                statement.setObject(4, revisionId);
                try (ResultSet row = statement.executeQuery()) {
                    return row.next()
                            ? Optional.of(JdbcJson.read(mapper, row.getString(1), PolicyDraftRevision.class))
                            : Optional.empty();
                }
            }
        });
    }

    private static void bindScope(PreparedStatement statement, ShariaExecutionScope scope) throws java.sql.SQLException {
        statement.setObject(1, scope.tenantId().value());
        statement.setString(2, scope.ownerScope().kind().name());
        statement.setString(3, scope.ownerScope().ownerReference());
    }
}
