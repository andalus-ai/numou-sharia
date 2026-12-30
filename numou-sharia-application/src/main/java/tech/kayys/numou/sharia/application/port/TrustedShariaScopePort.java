package tech.kayys.numou.sharia.application.port;

/** Resolves authenticated tenant identity and owner scope from trusted server-side execution context. */
@FunctionalInterface
public interface TrustedShariaScopePort {
    ShariaExecutionScope currentScope();
}
