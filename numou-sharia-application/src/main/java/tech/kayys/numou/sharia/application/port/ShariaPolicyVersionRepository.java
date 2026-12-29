package tech.kayys.numou.sharia.application.port;

import java.util.List;
import java.util.concurrent.CompletionStage;
import tech.kayys.numou.sharia.domain.PolicyVersion;
import tech.kayys.numou.sharia.domain.PolicyVersionId;

/** Resolves only the exact IDs requested, within the authenticated tenant and owner scope. */
public interface ShariaPolicyVersionRepository {
    CompletionStage<List<PolicyVersion>> findByIds(ShariaExecutionScope scope, List<PolicyVersionId> ids);
}
