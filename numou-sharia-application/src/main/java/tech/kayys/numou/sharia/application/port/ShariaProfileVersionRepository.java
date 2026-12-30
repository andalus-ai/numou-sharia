package tech.kayys.numou.sharia.application.port;

import java.time.Instant;
import java.util.Optional;
import java.util.concurrent.CompletionStage;
import tech.kayys.numou.sharia.domain.ShariaProfileVersion;

public interface ShariaProfileVersionRepository {
    CompletionStage<Optional<ShariaProfileVersion>> findEffective(
            ShariaExecutionScope scope, ShariaTransaction transaction, java.util.Optional<String> jurisdiction, Instant at);
}
