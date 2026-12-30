package tech.kayys.numou.sharia.application.port;

import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletionStage;
import tech.kayys.numou.sharia.domain.PolicyDraftRevision;
import tech.kayys.numou.sharia.domain.PolicyId;

public interface PolicyDraftRevisionStore {
    CompletionStage<Void> append(ShariaExecutionScope scope, ShariaTransaction transaction,
            PolicyDraftRevision revision, int expectedPreviousRevision);
    CompletionStage<Integer> latestRevision(ShariaExecutionScope scope, ShariaTransaction transaction, PolicyId policyId);
    CompletionStage<Optional<PolicyDraftRevision>> findByRevisionId(
            ShariaExecutionScope scope, ShariaTransaction transaction, UUID revisionId);
}
