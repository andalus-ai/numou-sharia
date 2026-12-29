package tech.kayys.numou.sharia.application.command;
import java.time.Clock;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.CompletionStage;
import java.util.function.Supplier;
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
        this.scopePort = Objects.requireNonNull(scopePort); this.profiles = Objects.requireNonNull(profiles);
        this.policies = Objects.requireNonNull(policies); this.decisions = Objects.requireNonNull(decisions);
        this.audit = Objects.requireNonNull(audit); this.unitOfWork = Objects.requireNonNull(unitOfWork);
        this.idempotency = Objects.requireNonNull(idempotency); this.evaluator = Objects.requireNonNull(evaluator);
        this.clock = Objects.requireNonNull(clock);
    }

    public CompletionStage<ApplicabilityDecision> handle(EvaluateApplicabilityCommand command) {
        Objects.requireNonNull(command, "command");
        ProfileScope scope = Objects.requireNonNull(scopePort.currentScope(), "trusted scope");
        String fingerprint = fingerprint(command);
        Supplier<CompletionStage<ApplicabilityDecision>> operation = () -> evaluateAndAppend(scope, command);
        return idempotency.execute(scope, command.idempotencyKey(), fingerprint, operation);
    }

    private CompletionStage<ApplicabilityDecision> evaluateAndAppend(ProfileScope scope, EvaluateApplicabilityCommand command) {
        var at = clock.instant();
        return profiles.findEffective(scope, at).thenCompose(profile -> {
            if (profile.isEmpty()) {
                PolicyApplicabilityContext context = context(scope, command, at);
                ApplicabilityDecision result = evaluator.evaluate(profile, List.of(), context);
                return persist(scope, result, at);
            }
            ShariaProfileVersion version = profile.orElseThrow();
            List<PolicyVersionId> ids = version.policyBindings().stream()
                    .map(ProfilePolicyBinding::policyVersionId)
                    .filter(id -> !version.excludedPolicyVersions().contains(id)).distinct().toList();
            return policies.findByIds(scope, ids).thenCompose(found -> {
                ApplicabilityDecision result = evaluator.evaluate(profile, found, context(scope, command, at));
                return persist(scope, result, at);
            });
        });
    }

    private CompletionStage<ApplicabilityDecision> persist(ProfileScope scope, ApplicabilityDecision result,
            java.time.Instant at) {
        String decisionId = java.util.UUID.randomUUID().toString();
        return unitOfWork.execute(() -> decisions.append(scope, decisionId, result)
                .thenCompose(ignored -> audit.append(scope, new ShariaAuditPort.AuditRecord(
                        "SHARIA_POLICY_APPLICABILITY_EVALUATED", decisionId, at,
                        Map.of("status", result.status().name(),
                                "profileVersionId", result.profileVersionId().map(id -> id.value().toString()).orElse(""),
                                "policyVersionCount", Integer.toString(result.applicablePolicyVersions().size())))))
                .thenApply(ignored -> result));
    }

    private static PolicyApplicabilityContext context(ProfileScope scope, EvaluateApplicabilityCommand command,
            java.time.Instant at) {
        return new PolicyApplicabilityContext(scope, command.domainScope(), command.activity(),
                command.jurisdiction(), at, command.attributes());
    }

    private static String fingerprint(EvaluateApplicabilityCommand command) {
        String canonical = command.domainScope().orElse("") + "|" + command.activity().orElse("") + "|"
                + command.jurisdiction().orElse("") + "|" + new java.util.TreeMap<>(command.attributes());
        try {
            byte[] digest = java.security.MessageDigest.getInstance("SHA-256")
                    .digest(canonical.getBytes(java.nio.charset.StandardCharsets.UTF_8));
            return java.util.HexFormat.of().formatHex(digest);
        } catch (java.security.NoSuchAlgorithmException impossible) {
            throw new IllegalStateException("SHA-256 is required by the Java platform", impossible);
        }
    }
}
