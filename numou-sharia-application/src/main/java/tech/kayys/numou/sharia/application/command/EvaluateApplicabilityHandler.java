package tech.kayys.numou.sharia.application.command;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.CompletionStage;
import tech.kayys.numou.sharia.application.port.*;
import tech.kayys.numou.sharia.domain.*;

/** Orchestrates trusted scope resolution, exact-version lookup, deterministic evaluation and atomic history append. */
public final class EvaluateApplicabilityHandler {
    private final TrustedShariaScopePort scopePort;
    private final ShariaProfileVersionRepository profiles;
    private final ShariaPolicyVersionRepository policies;
    private final ApplicabilityDecisionRepository decisions;
    private final ShariaAuditPort audit;
    private final ShariaUnitOfWork unitOfWork;
    private final ApplicabilityIdempotencyPort idempotency;
    private final PolicyApplicabilityEvaluator evaluator;
    private final Clock clock;

    public EvaluateApplicabilityHandler(TrustedShariaScopePort scopePort, ShariaProfileVersionRepository profiles,
            ShariaPolicyVersionRepository policies, ApplicabilityDecisionRepository decisions, ShariaAuditPort audit,
            ShariaUnitOfWork unitOfWork, ApplicabilityIdempotencyPort idempotency,
            PolicyApplicabilityEvaluator evaluator, Clock clock) {
        this.scopePort = Objects.requireNonNull(scopePort);
        this.profiles = Objects.requireNonNull(profiles);
        this.policies = Objects.requireNonNull(policies);
        this.decisions = Objects.requireNonNull(decisions);
        this.audit = Objects.requireNonNull(audit);
        this.unitOfWork = Objects.requireNonNull(unitOfWork);
        this.idempotency = Objects.requireNonNull(idempotency);
        this.evaluator = Objects.requireNonNull(evaluator);
        this.clock = Objects.requireNonNull(clock);
    }

    public CompletionStage<ApplicabilityDecision> handle(EvaluateApplicabilityCommand command) {
        Objects.requireNonNull(command, "command");
        ShariaExecutionScope scope = Objects.requireNonNull(scopePort.currentScope(), "trusted execution scope");
        String fingerprint = fingerprint(command);
        // Idempotency must be inside the same transaction as the operation it protects.
        return unitOfWork.execute(scope, transaction -> idempotency.execute(scope, transaction,
                command.idempotencyKey(), fingerprint, () -> evaluateAndAppend(scope, transaction, command)));
    }

    private CompletionStage<ApplicabilityDecision> evaluateAndAppend(
            ShariaExecutionScope scope, ShariaTransaction transaction, EvaluateApplicabilityCommand command) {
        Instant at = clock.instant();
        return profiles.findEffective(scope, transaction, command.jurisdiction(), at).thenCompose(profile -> {
            if (profile.isEmpty()) {
                ApplicabilityDecision result = evaluator.evaluate(profile, List.of(), context(scope, command, at));
                return persist(scope, transaction, result, at);
            }
            ShariaProfileVersion version = profile.orElseThrow();
            List<PolicyVersionId> ids = version.policyBindings().stream()
                    .map(ProfilePolicyBinding::policyVersionId)
                    .filter(id -> !version.excludedPolicyVersions().contains(id)).distinct().toList();
            return policies.findByIds(scope, transaction, ids, at).thenCompose(found -> {
                ApplicabilityDecision result = evaluator.evaluate(profile, found, context(scope, command, at));
                return persist(scope, transaction, result, at);
            });
        });
    }

    private CompletionStage<ApplicabilityDecision> persist(
            ShariaExecutionScope scope, ShariaTransaction transaction, ApplicabilityDecision result, Instant at) {
        String decisionId = java.util.UUID.randomUUID().toString();
        return decisions.append(scope, transaction, decisionId, result)
                .thenCompose(ignored -> audit.append(scope, transaction, new ShariaAuditPort.AuditRecord(
                        "SHARIA_POLICY_APPLICABILITY_EVALUATED", decisionId, at,
                        Map.of("status", result.status().name(),
                                "profileVersionId", result.profileVersionId().map(id -> id.value().toString()).orElse(""),
                                "policyVersionCount", Integer.toString(result.applicablePolicyVersions().size())))))
                .thenApply(ignored -> result);
    }

    private static PolicyApplicabilityContext context(
            ShariaExecutionScope scope, EvaluateApplicabilityCommand command, Instant at) {
        return new PolicyApplicabilityContext(scope.ownerScope(), command.domainScope(), command.activity(),
                command.jurisdiction(), at, command.attributes());
    }

    private static void appendField(StringBuilder target, String value) {
        target.append(value.length()).append(':').append(value);
    }

    private static String fingerprint(EvaluateApplicabilityCommand command) {
        StringBuilder canonical = new StringBuilder();
        appendField(canonical, command.domainScope().orElse(""));
        appendField(canonical, command.activity().orElse(""));
        appendField(canonical, command.jurisdiction().orElse(""));
        java.util.TreeMap<String, String> attributes = new java.util.TreeMap<>(command.attributes());
        canonical.append(attributes.size()).append(';');
        attributes.forEach((key, value) -> {
            appendField(canonical, key);
            appendField(canonical, value);
        });
        try {
            byte[] digest = java.security.MessageDigest.getInstance("SHA-256")
                    .digest(canonical.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8));
            return java.util.HexFormat.of().formatHex(digest);
        } catch (java.security.NoSuchAlgorithmException impossible) {
            throw new IllegalStateException("SHA-256 is required by the Java platform", impossible);
        }
    }
}
