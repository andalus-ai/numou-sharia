package tech.kayys.numou.sharia.application.port;

import java.util.concurrent.CompletionStage;
import tech.kayys.numou.sharia.domain.ShariaProfileVersion;

/** Appends a new immutable profile version within the trusted tenant and owner scope. */
public interface ShariaProfileVersionStore {
    CompletionStage<Void> append(ShariaExecutionScope scope, ShariaTransaction transaction, ShariaProfileVersion version);
}
