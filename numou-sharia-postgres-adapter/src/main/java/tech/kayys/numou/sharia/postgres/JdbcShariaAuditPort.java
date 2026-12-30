package tech.kayys.numou.sharia.postgres;

import java.sql.PreparedStatement;
import java.util.concurrent.CompletionStage;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import tech.kayys.numou.sharia.application.port.*;

@ApplicationScoped
public class JdbcShariaAuditPort implements ShariaAuditPort {
    private final ObjectMapper mapper;

    @Inject
    public JdbcShariaAuditPort(ObjectMapper mapper) {
        this.mapper = mapper;
    }

    @Override
    public CompletionStage<Void> append(ShariaExecutionScope scope, ShariaTransaction transaction, AuditRecord record) {
        return JdbcShariaProfileVersionRepository.requireTransaction(scope, transaction).submit(connection -> {
            String sql = """
                    INSERT INTO sharia_audit_record
                    (tenant_id, owner_scope_kind, owner_scope_ref, action, subject_id, occurred_at, attributes)
                    VALUES (?, ?, ?, ?, ?, ?, ?::jsonb)
                    """;
            try (PreparedStatement statement = connection.prepareStatement(sql)) {
                statement.setObject(1, scope.tenantId().value());
                statement.setString(2, scope.ownerScope().kind().name());
                statement.setString(3, scope.ownerScope().ownerReference());
                statement.setString(4, record.action());
                statement.setString(5, record.subjectId());
                statement.setTimestamp(6, java.sql.Timestamp.from(record.occurredAt()));
                statement.setString(7, JdbcJson.write(mapper, record.attributes()));
                statement.executeUpdate();
                return null;
            }
        });
    }
}
