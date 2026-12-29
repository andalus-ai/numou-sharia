package tech.kayys.numou.sharia.application.port;
import java.time.Instant;
import java.util.Optional;
import java.util.concurrent.CompletionStage;
import tech.kayys.numou.sharia.domain.ProfileScope;
import tech.kayys.numou.sharia.domain.ShariaProfileVersion;
/** Tenant-scoped lookup; implementations must never return a profile owned by another scope. */
public interface ShariaProfileVersionRepository {
    CompletionStage<Optional<ShariaProfileVersion>> findEffective(ProfileScope scope, Instant at);
}
