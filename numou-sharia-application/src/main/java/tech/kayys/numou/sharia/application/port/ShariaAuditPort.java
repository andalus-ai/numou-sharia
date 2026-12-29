package tech.kayys.numou.sharia.application.port;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.CompletionStage;
import tech.kayys.numou.sharia.domain.ProfileScope;
/** Appends an audit record in the same unit of work as the decision. */
public interface ShariaAuditPort {
    CompletionStage<Void> append(ProfileScope scope, AuditRecord record);
    record AuditRecord(String action, String subjectId, Instant occurredAt, Map<String, String> attributes) {
        public AuditRecord {
            if (action == null || action.isBlank()) throw new IllegalArgumentException("action is required");
            if (subjectId == null || subjectId.isBlank()) throw new IllegalArgumentException("subjectId is required");
            java.util.Objects.requireNonNull(occurredAt, "occurredAt");
            attributes = Map.copyOf(java.util.Objects.requireNonNull(attributes, "attributes"));
        }
    }
}
