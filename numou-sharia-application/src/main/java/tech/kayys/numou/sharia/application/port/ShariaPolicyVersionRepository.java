package tech.kayys.numou.sharia.application.port;
import java.util.List;
import java.util.concurrent.CompletionStage;
import tech.kayys.numou.sharia.domain.PolicyVersion;
import tech.kayys.numou.sharia.domain.PolicyVersionId;
import tech.kayys.numou.sharia.domain.ProfileScope;
/** Resolves only the exact IDs requested, within the trusted owner scope. */
public interface ShariaPolicyVersionRepository {
    CompletionStage<List<PolicyVersion>> findByIds(ProfileScope scope, List<PolicyVersionId> ids);
}
