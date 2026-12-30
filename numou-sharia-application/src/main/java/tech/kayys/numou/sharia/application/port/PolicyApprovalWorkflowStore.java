package tech.kayys.numou.sharia.application.port;

import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletionStage;
import tech.kayys.numou.sharia.domain.PolicyFormalApproval;

/** Append-only formal approval evidence, scoped to the exact draft revision. */
public interface PolicyApprovalWorkflowStore {
    CompletionStage<Void> appendApproval(ShariaExecutionScope scope, ShariaTransaction transaction,
            PolicyFormalApproval approval);
    CompletionStage<Optional<PolicyFormalApproval>> findApproval(ShariaExecutionScope scope,
            ShariaTransaction transaction, UUID revisionId);
}
