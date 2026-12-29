package tech.kayys.numou.sharia.application.port;
import java.util.concurrent.CompletionStage;
import java.util.function.Supplier;
/** Atomic boundary for decision append, audit append and any outbox event append. */
public interface ShariaUnitOfWork {
    <T> CompletionStage<T> execute(Supplier<CompletionStage<T>> work);
}
