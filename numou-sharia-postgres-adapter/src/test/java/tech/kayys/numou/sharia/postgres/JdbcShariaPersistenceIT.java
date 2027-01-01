package tech.kayys.numou.sharia.postgres;

import static org.junit.jupiter.api.Assertions.*;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.Statement;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import javax.sql.DataSource;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.postgresql.ds.PGSimpleDataSource;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jdk8.Jdk8Module;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.flywaydb.core.Flyway;
import tech.kayys.numou.foundation.domain.tenant.TenantId;
import tech.kayys.numou.sharia.application.command.*;
import tech.kayys.numou.sharia.application.port.*;
import tech.kayys.numou.sharia.domain.*;

@Testcontainers(disabledWithoutDocker = true)
class JdbcShariaPersistenceIT {
    private static final Instant NOW = Instant.parse("2026-12-30T00:00:00Z");

    @Container
    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:16-alpine")
            .withDatabaseName("sharia").withUsername("postgres").withPassword("postgres");

    private static DataSource appDataSource;
    private static JdbcShariaUnitOfWork unitOfWork;
    private static JdbcShariaProfileVersionRepository profiles;
    private static JdbcShariaProfileVersionStore profileStore;
    private static JdbcShariaPolicyVersionRepository policies;
    private static JdbcShariaPolicyVersionStore policyStore;
    private static JdbcShariaLifecycleEventStore lifecycleEvents;
    private static JdbcShariaAdministrationIdempotencyPort adminIdempotency;
    private static JdbcPolicyDraftRevisionStore draftRevisions;
    private static JdbcPolicyReviewWorkflowStore reviewWorkflow;
    private static JdbcPolicyApprovalWorkflowStore approvalWorkflow;
    private static JdbcApplicabilityDecisionRepository decisions;
    private static JdbcShariaAuditPort audit;
    private static JdbcApplicabilityIdempotencyPort idempotency;
    private static ObjectMapper mapper;

    @BeforeAll
    static void initializeDatabase() throws Exception {
        DataSource admin = dataSource(POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword());
        Flyway.configure().dataSource(admin).locations("classpath:db/migration").load().migrate();
        try (Connection connection = admin.getConnection(); Statement statement = connection.createStatement()) {
            statement.execute("CREATE ROLE sharia_app LOGIN PASSWORD 'sharia_app' NOSUPERUSER NOBYPASSRLS");
            statement.execute("GRANT USAGE ON SCHEMA public TO sharia_app");
            statement.execute("GRANT SELECT, INSERT ON sharia_profile_version, sharia_policy_version, sharia_policy_lifecycle_event, sharia_profile_lifecycle_event, sharia_applicability_decision, sharia_audit_record, sharia_policy_draft_revision, sharia_policy_review_submission, sharia_policy_review_decision, sharia_policy_formal_approval TO sharia_app");
            statement.execute("GRANT SELECT, INSERT, UPDATE ON sharia_idempotency, sharia_admin_idempotency TO sharia_app");
        }
        appDataSource = dataSource(POSTGRES.getJdbcUrl(), "sharia_app", "sharia_app");
        mapper = new ObjectMapper().registerModule(new Jdk8Module()).registerModule(new JavaTimeModule());
        unitOfWork = new JdbcShariaUnitOfWork(appDataSource);
        profiles = new JdbcShariaProfileVersionRepository(mapper);
        profileStore = new JdbcShariaProfileVersionStore(mapper);
        policies = new JdbcShariaPolicyVersionRepository(mapper);
        policyStore = new JdbcShariaPolicyVersionStore(mapper);
        lifecycleEvents = new JdbcShariaLifecycleEventStore();
        adminIdempotency = new JdbcShariaAdministrationIdempotencyPort();
        draftRevisions = new JdbcPolicyDraftRevisionStore(mapper);
        reviewWorkflow = new JdbcPolicyReviewWorkflowStore();
        approvalWorkflow = new JdbcPolicyApprovalWorkflowStore();
        decisions = new JdbcApplicabilityDecisionRepository(mapper);
        audit = new JdbcShariaAuditPort(mapper);
        idempotency = new JdbcApplicabilityIdempotencyPort(mapper);
    }

    @BeforeEach
    void cleanDatabase() throws Exception {
        try (Connection connection = DriverManager.getConnection(POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword());
             Statement statement = connection.createStatement()) {
            statement.execute("TRUNCATE sharia_policy_formal_approval, sharia_policy_review_decision, sharia_policy_review_submission, sharia_policy_draft_revision, sharia_admin_idempotency, sharia_idempotency, sharia_audit_record, sharia_applicability_decision, sharia_policy_lifecycle_event, sharia_profile_lifecycle_event, sharia_policy_version, sharia_profile_version CASCADE");
        }
    }


    @Test
    void applicationHandlersApproveAndPublishExactDraftAtomicallyWithPostgresAdapters() {
        ShariaExecutionScope scope = scope(UUID.randomUUID(), "tenant:approval-publication");
        PolicyVersion draft = draftPolicy();
        PolicyDraftRevision revision = new PolicyDraftRevision(UUID.randomUUID(), draft, 1, NOW, "actor:author");
        unitOfWork.execute(scope, tx -> draftRevisions.append(scope, tx, revision, 0))
                .toCompletableFuture().join();

        ShariaAdministrationAuthorizationPort authorization = (s, permission, resource) ->
                CompletableFuture.completedFuture(new ShariaAdministrationAuthorizationPort.AuthorizationGrant(
                        permission == ShariaAdministrationAuthorizationPort.Permission.POLICY_APPROVE
                                ? "actor:approver" : "actor:publisher",
                        "authority:sharia-board", "resolution:" + permission.name().toLowerCase()));
        ShariaPolicyApprovalGovernancePort governance = (s, policy, revisionId, digest, approver) ->
                CompletableFuture.completedFuture(
                        new ShariaPolicyApprovalGovernancePort.ApprovalEligibility(true, "QUORUM_SATISFIED"));

        ApprovePolicyDraftHandler approve = new ApprovePolicyDraftHandler(() -> scope, authorization,
                adminIdempotency, draftRevisions, governance, approvalWorkflow, audit, unitOfWork,
                Clock.fixed(NOW.plusSeconds(60), ZoneOffset.UTC));
        PublishApprovedPolicyHandler publish = new PublishApprovedPolicyHandler(() -> scope, authorization,
                adminIdempotency, draftRevisions, approvalWorkflow, policyStore, audit, unitOfWork,
                Clock.fixed(NOW.plusSeconds(120), ZoneOffset.UTC));

        ApprovePolicyDraftCommand approveCommand = new ApprovePolicyDraftCommand("approve-m1-14",
                revision.revisionId());
        approve.handle(approveCommand).toCompletableFuture().join();
        approve.handle(approveCommand).toCompletableFuture().join();

        assertEquals(1, count("sharia_policy_formal_approval"));
        assertEquals(1, count("sharia_admin_idempotency"));
        assertEquals(1, count("sharia_audit_record"));
        assertEquals(0, count("sharia_policy_version"));

        PublishApprovedPolicyCommand publishCommand = new PublishApprovedPolicyCommand("publish-m1-14",
                revision.revisionId());
        publish.handle(publishCommand).toCompletableFuture().join();
        publish.handle(publishCommand).toCompletableFuture().join();

        assertEquals(1, count("sharia_policy_formal_approval"));
        assertEquals(1, count("sharia_policy_version"));
        assertEquals(2, count("sharia_audit_record"));
        assertEquals(2, count("sharia_admin_idempotency"));

        PolicyVersion stored = unitOfWork.execute(scope, tx ->
                policies.findByIds(scope, tx, List.of(draft.id()), NOW.plusSeconds(180))
                        .thenApply(found -> found.getFirst())).toCompletableFuture().join();
        assertEquals(PolicyStatus.PUBLISHED, stored.status());
        assertEquals(Optional.of(NOW.plusSeconds(120)), stored.publishedAt());
        assertEquals(draft.effectiveFrom(), stored.effectiveFrom());

        assertThrows(java.util.concurrent.CompletionException.class, () ->
                publish.handle(new PublishApprovedPolicyCommand("publish-again-different-key",
                        revision.revisionId())).toCompletableFuture().join());
        assertEquals(1, count("sharia_policy_version"));
        assertEquals(2, count("sharia_audit_record"));
    }

    @Test
    void publicationAuditFailureRollsBackPublishedSnapshotAndIdempotencyReservation() {
        ShariaExecutionScope scope = scope(UUID.randomUUID(), "tenant:publication-rollback");
        PolicyVersion draft = draftPolicy();
        PolicyDraftRevision revision = new PolicyDraftRevision(UUID.randomUUID(), draft, 1, NOW, "actor:author");
        unitOfWork.execute(scope, tx -> draftRevisions.append(scope, tx, revision, 0))
                .toCompletableFuture().join();

        ShariaAdministrationAuthorizationPort authorization = (s, permission, resource) ->
                CompletableFuture.completedFuture(new ShariaAdministrationAuthorizationPort.AuthorizationGrant(
                        "actor:administrator", "authority:board", "resolution:" + permission.name()));
        ShariaPolicyApprovalGovernancePort governance = (s, policy, revisionId, digest, approver) ->
                CompletableFuture.completedFuture(
                        new ShariaPolicyApprovalGovernancePort.ApprovalEligibility(true, "ELIGIBLE"));
        ApprovePolicyDraftHandler approve = new ApprovePolicyDraftHandler(() -> scope, authorization,
                adminIdempotency, draftRevisions, governance, approvalWorkflow, audit, unitOfWork,
                Clock.fixed(NOW.plusSeconds(60), ZoneOffset.UTC));
        approve.handle(new ApprovePolicyDraftCommand("approve-before-rollback", revision.revisionId()))
                .toCompletableFuture().join();

        ShariaAuditPort failingAudit = (s, tx, record) ->
                CompletableFuture.failedFuture(new IllegalStateException("simulated publication audit failure"));
        PublishApprovedPolicyHandler publish = new PublishApprovedPolicyHandler(() -> scope, authorization,
                adminIdempotency, draftRevisions, approvalWorkflow, policyStore, failingAudit, unitOfWork,
                Clock.fixed(NOW.plusSeconds(120), ZoneOffset.UTC));

        assertThrows(java.util.concurrent.CompletionException.class, () ->
                publish.handle(new PublishApprovedPolicyCommand("publish-rollback", revision.revisionId()))
                        .toCompletableFuture().join());
        assertEquals(0, count("sharia_policy_version"));
        assertEquals(1, count("sharia_policy_formal_approval"));
        assertEquals(1, count("sharia_admin_idempotency"));
        assertEquals(1, count("sharia_audit_record"));
    }

    @Test
    void persistsFormalApprovalPinnedToExactRevisionWithTenantIsolationAndAppendOnlyConstraint() {
        ShariaExecutionScope scope = scope(UUID.randomUUID(), "tenant:formal-approval");
        PolicyVersion draft = draftPolicy();
        PolicyDraftRevision revision = new PolicyDraftRevision(UUID.randomUUID(), draft, 1, NOW, "actor:author");
        PolicyFormalApproval approval = new PolicyFormalApproval(UUID.randomUUID(), revision.revisionId(),
                "c".repeat(64), new PolicyApproval("authority:sharia-board", "resolution:approval-17",
                        NOW.plusSeconds(60)), "actor:approver", NOW.plusSeconds(60));

        unitOfWork.execute(scope, tx -> draftRevisions.append(scope, tx, revision, 0)
                .thenCompose(ignored -> approvalWorkflow.appendApproval(scope, tx, approval)))
                .toCompletableFuture().join();

        var found = unitOfWork.execute(scope, tx -> approvalWorkflow.findApproval(scope, tx, revision.revisionId()))
                .toCompletableFuture().join();
        assertEquals(Optional.of(approval), found);
        assertEquals(1, count("sharia_policy_formal_approval"));

        ShariaExecutionScope otherTenant = scope(UUID.randomUUID(), "tenant:formal-approval");
        var isolated = unitOfWork.execute(otherTenant, tx ->
                approvalWorkflow.findApproval(otherTenant, tx, revision.revisionId()))
                .toCompletableFuture().join();
        assertTrue(isolated.isEmpty());

        PolicyFormalApproval duplicate = new PolicyFormalApproval(UUID.randomUUID(), revision.revisionId(),
                "c".repeat(64), new PolicyApproval("authority:other", "resolution:other",
                        NOW.plusSeconds(70)), "actor:other-approver", NOW.plusSeconds(70));
        assertThrows(RuntimeException.class, () -> unitOfWork.execute(scope, tx ->
                approvalWorkflow.appendApproval(scope, tx, duplicate)).toCompletableFuture().join());
        assertEquals(1, count("sharia_policy_formal_approval"));

        assertThrows(RuntimeException.class, () -> {
            try (Connection connection = DriverManager.getConnection(POSTGRES.getJdbcUrl(),
                    POSTGRES.getUsername(), POSTGRES.getPassword());
                 Statement statement = connection.createStatement()) {
                statement.executeUpdate("UPDATE sharia_policy_formal_approval SET approver_reference = 'tampered'");
            } catch (Exception failure) {
                throw new IllegalStateException(failure);
            }
        });
    }

    @Test
    void persistsExactRevisionReviewSubmissionAndAppendOnlyDecisionUnderTenantRls() {
        ShariaExecutionScope scope = scope(UUID.randomUUID(), "tenant:review-workflow");
        PolicyVersion draft = draftPolicy();
        PolicyDraftRevision revision = new PolicyDraftRevision(UUID.randomUUID(), draft, 1, NOW, "actor:author");
        UUID submissionId = UUID.randomUUID();
        PolicyReviewSubmission submission = new PolicyReviewSubmission(submissionId, revision.revisionId(),
                "a".repeat(64), NOW.plusSeconds(10), "actor:submitter");
        PolicyReviewDecision decision = new PolicyReviewDecision(UUID.randomUUID(), submissionId,
                revision.revisionId(), submission.contentDigest(), PolicyReviewDecision.ReviewOutcome.ACCEPTED,
                "actor:reviewer", "authority:board", "resolution:review-1", NOW.plusSeconds(20),
                "Reviewed source evidence and contractual conditions.");

        unitOfWork.execute(scope, tx -> draftRevisions.append(scope, tx, revision, 0)
                .thenCompose(ignored -> reviewWorkflow.appendSubmission(scope, tx, submission))
                .thenCompose(ignored -> reviewWorkflow.appendDecision(scope, tx, decision)))
                .toCompletableFuture().join();

        assertEquals(1, count("sharia_policy_draft_revision"));
        assertEquals(1, count("sharia_policy_review_submission"));
        assertEquals(1, count("sharia_policy_review_decision"));

        ShariaExecutionScope otherTenant = scope(UUID.randomUUID(), "tenant:review-workflow");
        var isolated = unitOfWork.execute(otherTenant, tx ->
                reviewWorkflow.findSubmission(otherTenant, tx, submissionId))
                .toCompletableFuture().join();
        assertTrue(isolated.isEmpty());

        assertThrows(RuntimeException.class, () -> unitOfWork.execute(scope, tx ->
                reviewWorkflow.appendDecision(scope, tx, new PolicyReviewDecision(UUID.randomUUID(), submissionId,
                        revision.revisionId(), submission.contentDigest(), PolicyReviewDecision.ReviewOutcome.REJECTED,
                        "actor:reviewer", "authority:board", "resolution:review-2", NOW.plusSeconds(30),
                        "Second decision from the same reviewer.")))
                .toCompletableFuture().join());
        assertEquals(1, count("sharia_policy_review_decision"));
    }

    @Test
    void persistsAndResolvesExactSnapshotsWithoutCrossTenantReads() {
        ShariaExecutionScope scope = scope(UUID.randomUUID(), "tenant:alpha");
        PolicyVersion policy = publishedPolicy();
        ShariaProfileVersion profile = publishedProfile(scope.ownerScope(), policy);
        seed(scope, policy, profile);

        List<?> result = unitOfWork.execute(scope, tx ->
                profiles.findEffective(scope, tx, Optional.of("id"), NOW).thenCompose(foundProfile ->
                        policies.findByIds(scope, tx, List.of(policy.id()), NOW).thenApply(foundPolicies ->
                                List.of(foundProfile.orElseThrow(), foundPolicies.getFirst()))))
                .toCompletableFuture().join();

        assertEquals(profile, result.get(0));
        assertEquals(policy, result.get(1));

        ShariaExecutionScope otherTenant = scope(UUID.randomUUID(), "tenant:alpha");
        var isolated = unitOfWork.execute(otherTenant, tx ->
                profiles.findEffective(otherTenant, tx, Optional.of("id"), NOW).thenCompose(foundProfile ->
                        policies.findByIds(otherTenant, tx, List.of(policy.id()), NOW)
                                .thenApply(foundPolicies -> List.of(foundProfile.isPresent(), !foundPolicies.isEmpty()))))
                .toCompletableFuture().join();
        assertEquals(List.of(false, false), isolated);
    }

    @Test
    void administrativeIdempotencyReplaysOnceAndRejectsFingerprintReuse() {
        ShariaExecutionScope scope = scope(UUID.randomUUID(), "tenant:admin-idempotency");
        java.util.concurrent.atomic.AtomicInteger executions = new java.util.concurrent.atomic.AtomicInteger();
        unitOfWork.execute(scope, tx -> adminIdempotency.execute(scope, tx, "admin-1", "a".repeat(64), () -> {
            executions.incrementAndGet();
            return CompletableFuture.completedFuture(null);
        }).thenCompose(ignored -> adminIdempotency.execute(scope, tx, "admin-1", "a".repeat(64), () -> {
            executions.incrementAndGet();
            return CompletableFuture.completedFuture(null);
        }))).toCompletableFuture().join();
        assertEquals(1, executions.get());
        assertEquals(1, count("sharia_admin_idempotency"));
        assertThrows(RuntimeException.class, () -> unitOfWork.execute(scope, tx ->
                adminIdempotency.execute(scope, tx, "admin-1", "b".repeat(64),
                        () -> CompletableFuture.completedFuture(null))).toCompletableFuture().join());
    }

    @Test
    void lifecycleEventsPreserveHistoricalApplicabilityAndWithdrawAtEffectiveTime() {
        ShariaExecutionScope scope = scope(UUID.randomUUID(), "tenant:lifecycle");
        PolicyVersion policy = publishedPolicy();
        ShariaProfileVersion profile = publishedProfile(scope.ownerScope(), policy);
        seed(scope, policy, profile);
        Instant withdrawnAt = NOW.minusSeconds(30);

        unitOfWork.execute(scope, tx -> lifecycleEvents.appendPolicyEvent(scope, tx,
                new ShariaLifecycleEventStore.PolicyLifecycleEvent(policy.id(),
                        ShariaLifecycleEventStore.PolicyEventType.WITHDRAWN, withdrawnAt,
                        "board:sharia", "resolution:withdrawal", Optional.empty()))
                .thenCompose(ignored -> lifecycleEvents.appendProfileEvent(scope, tx,
                        new ShariaLifecycleEventStore.ProfileLifecycleEvent(profile.id(),
                                ShariaLifecycleEventStore.ProfileEventType.WITHDRAWN, withdrawnAt,
                                "board:sharia", "resolution:profile-withdrawal"))))
                .toCompletableFuture().join();

        var before = unitOfWork.execute(scope, tx ->
                profiles.findEffective(scope, tx, Optional.of("id"), withdrawnAt.minusSeconds(1))
                        .thenCompose(found -> policies.findByIds(scope, tx, List.of(policy.id()), withdrawnAt.minusSeconds(1))
                                .thenApply(foundPolicies -> List.of(found.isPresent(), foundPolicies.size()))))
                .toCompletableFuture().join();
        var after = unitOfWork.execute(scope, tx ->
                profiles.findEffective(scope, tx, Optional.of("id"), withdrawnAt.plusSeconds(1))
                        .thenCompose(found -> policies.findByIds(scope, tx, List.of(policy.id()), withdrawnAt.plusSeconds(1))
                                .thenApply(foundPolicies -> List.of(found.isPresent(), foundPolicies.size()))))
                .toCompletableFuture().join();

        assertEquals(List.of(true, 1), before);
        assertEquals(List.of(false, 0), after);
        assertEquals(1, count("sharia_policy_lifecycle_event"));
        assertEquals(1, count("sharia_profile_lifecycle_event"));
    }

    @Test
    void concurrentDuplicateRequestsProduceOneDecisionAndOneAuditRecord() throws Exception {
        ShariaExecutionScope scope = scope(UUID.randomUUID(), "tenant:concurrent");
        PolicyVersion policy = publishedPolicy();
        ShariaProfileVersion profile = publishedProfile(scope.ownerScope(), policy);
        seed(scope, policy, profile);
        EvaluateApplicabilityHandler handler = handler(scope);

        var first = handler.handle(command("same-key", "capital"));
        var second = handler.handle(command("same-key", "capital"));
        CompletableFuture.allOf(first.toCompletableFuture(), second.toCompletableFuture()).join();

        assertEquals(first.toCompletableFuture().join(), second.toCompletableFuture().join());
        assertEquals(1, count("sharia_applicability_decision"));
        assertEquals(1, count("sharia_audit_record"));
        assertEquals(1, count("sharia_idempotency"));
        assertEquals(1, countWhere("sharia_idempotency", "state = 'COMPLETED'"));
    }

    @Test
    void reusingKeyWithDifferentFingerprintIsRejectedWithoutExtraWrites() {
        ShariaExecutionScope scope = scope(UUID.randomUUID(), "tenant:conflict");
        PolicyVersion policy = publishedPolicy();
        seed(scope, policy, publishedProfile(scope.ownerScope(), policy));
        EvaluateApplicabilityHandler handler = handler(scope);

        handler.handle(command("same-key", "capital")).toCompletableFuture().join();
        assertThrows(java.util.concurrent.CompletionException.class,
                () -> handler.handle(command("same-key", "distribution")).toCompletableFuture().join());

        assertEquals(1, count("sharia_applicability_decision"));
        assertEquals(1, count("sharia_audit_record"));
        assertEquals(1, count("sharia_idempotency"));
    }

    @Test
    void auditFailureRollsBackReservationAndDecision() {
        ShariaExecutionScope scope = scope(UUID.randomUUID(), "tenant:rollback");
        PolicyVersion policy = publishedPolicy();
        seed(scope, policy, publishedProfile(scope.ownerScope(), policy));
        ShariaAuditPort failingAudit = (s, tx, record) ->
                CompletableFuture.failedFuture(new IllegalStateException("simulated audit failure"));
        EvaluateApplicabilityHandler handler = new EvaluateApplicabilityHandler(
                () -> scope, profiles, policies, decisions, failingAudit, unitOfWork, idempotency,
                new PolicyApplicabilityEvaluator(), Clock.fixed(NOW, ZoneOffset.UTC));

        assertThrows(java.util.concurrent.CompletionException.class,
                () -> handler.handle(command("rollback-key", "capital")).toCompletableFuture().join());

        assertEquals(0, count("sharia_applicability_decision"));
        assertEquals(0, count("sharia_audit_record"));
        assertEquals(0, count("sharia_idempotency"));
    }


    @Test
    void transactionTokenCannotBeReusedForAnotherOwnerScopeWithinSameTenant() {
        ShariaExecutionScope scope = scope(UUID.randomUUID(), "tenant:owner-a");
        ShariaExecutionScope otherOwner = new ShariaExecutionScope(scope.tenantId(),
                new ProfileScope(ProfileScope.Kind.TENANT, "tenant:owner-b"));

        assertThrows(java.util.concurrent.CompletionException.class,
                () -> unitOfWork.execute(scope, tx ->
                        profiles.findEffective(otherOwner, tx, Optional.of("id"), NOW))
                        .toCompletableFuture().join());
    }

    private static EvaluateApplicabilityHandler handler(ShariaExecutionScope scope) {
        return new EvaluateApplicabilityHandler(() -> scope, profiles, policies, decisions, audit, unitOfWork,
                idempotency, new PolicyApplicabilityEvaluator(), Clock.fixed(NOW, ZoneOffset.UTC));
    }

    private static void seed(ShariaExecutionScope scope, PolicyVersion policy, ShariaProfileVersion profile) {
        unitOfWork.execute(scope, tx -> policyStore.append(scope, tx, policy)
                .thenCompose(ignored -> profileStore.append(scope, tx, profile)))
                .toCompletableFuture().join();
    }

    private static EvaluateApplicabilityCommand command(String key, String activity) {
        return new EvaluateApplicabilityCommand(key, Optional.of("syirkah.mudharabah"),
                Optional.of(activity), Optional.of("id"), Map.of("contract", "mudharabah"));
    }

    private static PolicyVersion draftPolicy() {
        return new PolicyVersion(PolicyVersionId.newId(), PolicyId.newId(), 1, "Review workflow policy",
                "syirkah.mudharabah", "Policy statement for review",
                List.of(new PolicyRule("REVIEW-01", PolicyRuleKind.REQUIRED, "Evidence is required", List.of())),
                List.of(StandardVersionId.newId()), List.of(), List.of(), List.of(), PolicyStatus.DRAFT,
                Optional.empty(), NOW.minusSeconds(3600), Optional.empty(), Optional.empty(), Optional.empty(),
                Optional.empty(), Optional.empty(), Optional.empty());
    }

    private static PolicyVersion publishedPolicy() {
        PolicyVersion draft = new PolicyVersion(PolicyVersionId.newId(), PolicyId.newId(), 1, "Mudharabah policy",
                "syirkah.mudharabah", "Capital and profit rules",
                List.of(new PolicyRule("CAPITAL-01", PolicyRuleKind.REQUIRED, "Capital must be known", List.of())),
                List.of(StandardVersionId.newId()), List.of(), List.of(), List.of(), PolicyStatus.DRAFT,
                Optional.empty(), NOW.minusSeconds(3600), Optional.empty(), Optional.empty(), Optional.empty(),
                Optional.empty(), Optional.empty(), Optional.empty());
        return draft.submitForReview().approve(new PolicyApproval("board:sharia", "resolution:1", NOW.minusSeconds(1800)))
                .publish(NOW.minusSeconds(900));
    }

    private static ShariaProfileVersion publishedProfile(ProfileScope ownerScope, PolicyVersion policy) {
        return new ShariaProfileVersion(ShariaProfileVersionId.newId(), ShariaProfileId.newId(), 1, ownerScope, "id",
                List.of(new ProfilePolicyBinding(policy.id(), Set.of("syirkah.mudharabah"),
                        Set.of("capital"), Set.of("id"))), List.of(), ShariaProfileStatus.DRAFT,
                NOW.minusSeconds(3600), Optional.empty(), Optional.empty(), Optional.empty())
                .publish(NOW.minusSeconds(1800));
    }

    private static ShariaExecutionScope scope(UUID tenantId, String ownerRef) {
        return new ShariaExecutionScope(TenantId.of(tenantId),
                new ProfileScope(ProfileScope.Kind.TENANT, ownerRef));
    }

    private static DataSource dataSource(String url, String username, String password) {
        PGSimpleDataSource source = new PGSimpleDataSource();
        source.setUrl(url);
        source.setUser(username);
        source.setPassword(password);
        return source;
    }

    private static int count(String table) {
        return countWhere(table, "TRUE");
    }

    private static int countWhere(String table, String predicate) {
        try (Connection connection = DriverManager.getConnection(POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword());
             Statement statement = connection.createStatement();
             ResultSet rows = statement.executeQuery("SELECT count(*) FROM " + table + " WHERE " + predicate)) {
            rows.next();
            return rows.getInt(1);
        } catch (Exception failure) {
            throw new IllegalStateException(failure);
        }
    }
}
