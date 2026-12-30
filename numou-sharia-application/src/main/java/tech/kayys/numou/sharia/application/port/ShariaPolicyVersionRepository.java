package tech.kayys.numou.sharia.application.port;

import java.time.Instant;
import java.util.List;
import java.util.concurrent.CompletionStage;
import tech.kayys.numou.sharia.domain.PolicyVersion;
import tech.kayys.numou.sharia.domain.PolicyVersionId;

public interface ShariaPolicyVersionRepository {
    CompletionStage<List<PolicyVersion>> findByIds(ShariaExecutionScope scope, ShariaTransaction transaction,
            List<PolicyVersionId> ids, Instant asOf);
}
