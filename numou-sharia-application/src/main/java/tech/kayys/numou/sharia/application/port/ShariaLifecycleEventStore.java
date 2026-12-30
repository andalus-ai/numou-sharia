package tech.kayys.numou.sharia.application.port;

import java.time.Instant;
import java.util.Optional;
import java.util.concurrent.CompletionStage;
import tech.kayys.numou.sharia.domain.PolicyVersionId;
import tech.kayys.numou.sharia.domain.ShariaProfileVersionId;

/** Append-only lifecycle facts. Published snapshots are never rewritten to represent later decisions. */
public interface ShariaLifecycleEventStore {
    CompletionStage<Void> appendPolicyEvent(ShariaExecutionScope scope, ShariaTransaction transaction,
            PolicyLifecycleEvent event);
    CompletionStage<Void> appendProfileEvent(ShariaExecutionScope scope, ShariaTransaction transaction,
            ProfileLifecycleEvent event);

    record PolicyLifecycleEvent(PolicyVersionId policyVersionId, PolicyEventType type, Instant occurredAt,
            String authorityReference, String decisionReference, Optional<PolicyVersionId> successorVersionId) {
        public PolicyLifecycleEvent {
            java.util.Objects.requireNonNull(policyVersionId);
            java.util.Objects.requireNonNull(type);
            java.util.Objects.requireNonNull(occurredAt);
            authorityReference = required(authorityReference, "authorityReference");
            decisionReference = required(decisionReference, "decisionReference");
            successorVersionId = java.util.Objects.requireNonNull(successorVersionId);
            if ((type == PolicyEventType.SUPERSEDED) != successorVersionId.isPresent())
                throw new IllegalArgumentException("Only supersession events require a successor version");
            if (successorVersionId.filter(policyVersionId::equals).isPresent())
                throw new IllegalArgumentException("A policy version cannot supersede itself");
        }
    }

    record ProfileLifecycleEvent(ShariaProfileVersionId profileVersionId, ProfileEventType type, Instant occurredAt,
            String authorityReference, String decisionReference) {
        public ProfileLifecycleEvent {
            java.util.Objects.requireNonNull(profileVersionId);
            java.util.Objects.requireNonNull(type);
            java.util.Objects.requireNonNull(occurredAt);
            authorityReference = required(authorityReference, "authorityReference");
            decisionReference = required(decisionReference, "decisionReference");
        }
    }

    enum PolicyEventType { SUPERSEDED, WITHDRAWN }
    enum ProfileEventType { WITHDRAWN }

    private static String required(String value, String name) {
        java.util.Objects.requireNonNull(value, name);
        if (value.isBlank()) throw new IllegalArgumentException(name + " must not be blank");
        return value.trim();
    }
}
