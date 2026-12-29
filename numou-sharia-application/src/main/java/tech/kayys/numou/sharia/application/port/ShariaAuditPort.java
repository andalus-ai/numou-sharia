package tech.kayys.numou.sharia.application.port;

import java.time.Instant;
import java.util.Map;
import java.util.concurrent.CompletionStage;

/** Appends audit evidence in the same transaction as the decision and idempotency result. */
public interface ShariaAuditPort {
    CompletionStage<Void> append(ShariaExecutionScope scope, AuditRecord record);

    record AuditRecord(String action, String subjectId, Instant occurredAt, Map<String, String> attributes) {
        public AuditRecord {
            if (action == null || action.isBlank()) throw new IllegalArgumentException("action is required");
            if (subjectId == null || subjectId.isBlank()) throw new IllegalArgumentException("subjectId is required");
            java.util.Objects.requireNonNull(occurredAt, "occurredAt");
            attributes = Map.copyOf(java.util.Objects.requireNonNull(attributes, "attributes"));
        }
    }
}
