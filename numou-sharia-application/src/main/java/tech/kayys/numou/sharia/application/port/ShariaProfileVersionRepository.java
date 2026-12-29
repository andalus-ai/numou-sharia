package tech.kayys.numou.sharia.application.port;

import java.time.Instant;
import java.util.Optional;
import java.util.concurrent.CompletionStage;
import tech.kayys.numou.sharia.domain.ShariaProfileVersion;

/** Tenant- and owner-scoped lookup; implementations must never cross either boundary. */
public interface ShariaProfileVersionRepository {
    CompletionStage<Optional<ShariaProfileVersion>> findEffective(ShariaExecutionScope scope, Instant at);
}
