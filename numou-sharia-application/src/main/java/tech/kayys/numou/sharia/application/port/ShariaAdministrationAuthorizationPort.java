package tech.kayys.numou.sharia.application.port;

import java.util.concurrent.CompletionStage;

/** Host-owned authorization boundary. Implementations resolve the authenticated actor and authority. */
@FunctionalInterface
public interface ShariaAdministrationAuthorizationPort {
    CompletionStage<AuthorizationGrant> authorize(ShariaExecutionScope scope, Permission permission, String resourceReference);

    enum Permission {
        POLICY_WITHDRAW, POLICY_SUPERSEDE, PROFILE_WITHDRAW,
        POLICY_DRAFT_CREATE, POLICY_REVIEW_SUBMIT, POLICY_REVIEW_DECIDE, POLICY_APPROVE, POLICY_PUBLISH, PROFILE_PUBLISH
    }

    record AuthorizationGrant(String actorReference, String authorityReference, String decisionReference) {
        public AuthorizationGrant {
            actorReference = required(actorReference, "actorReference");
            authorityReference = required(authorityReference, "authorityReference");
            decisionReference = required(decisionReference, "decisionReference");
        }
        private static String required(String value, String name) {
            java.util.Objects.requireNonNull(value, name);
            if (value.isBlank()) throw new IllegalArgumentException(name + " must not be blank");
            return value.trim();
        }
    }
}
