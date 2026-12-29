package tech.kayys.numou.sharia.application.port;
import tech.kayys.numou.sharia.domain.ProfileScope;
/** Resolves the authenticated tenant/organization scope from trusted server-side execution context. */
public interface TrustedShariaScopePort { ProfileScope currentScope(); }
