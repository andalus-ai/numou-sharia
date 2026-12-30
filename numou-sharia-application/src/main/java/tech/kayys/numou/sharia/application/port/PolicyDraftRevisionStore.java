package tech.kayys.numou.sharia.application.port;

import java.util.concurrent.CompletionStage;
import tech.kayys.numou.sharia.domain.PolicyDraftRevision;
import tech.kayys.numou.sharia.domain.PolicyId;

/** Appends immutable draft revisions; implementations enforce the expected previous revision atomically. */
public interface PolicyDraftRevisionStore {
    CompletionStage<Void> append(ShariaExecutionScope scope, ShariaTransaction transaction,
            PolicyDraftRevision revision, int expectedPreviousRevision);
    CompletionStage<Integer> latestRevision(ShariaExecutionScope scope, ShariaTransaction transaction, PolicyId policyId);
}
