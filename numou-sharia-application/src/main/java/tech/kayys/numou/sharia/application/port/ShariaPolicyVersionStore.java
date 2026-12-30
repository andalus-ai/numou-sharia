package tech.kayys.numou.sharia.application.port;

import java.util.concurrent.CompletionStage;
import tech.kayys.numou.sharia.domain.PolicyVersion;

/** Appends a new immutable, exact policy version within the trusted tenant and owner scope. */
public interface ShariaPolicyVersionStore {
    CompletionStage<Void> append(ShariaExecutionScope scope, ShariaTransaction transaction, PolicyVersion version);
}
