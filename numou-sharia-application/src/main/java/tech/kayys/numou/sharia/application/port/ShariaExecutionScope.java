package tech.kayys.numou.sharia.application.port;

import java.util.Objects;
import tech.kayys.numou.foundation.domain.tenant.TenantId;
import tech.kayys.numou.sharia.domain.ProfileScope;

/**
 * Trusted execution boundary: authenticated platform tenant and Sharia owner scope are distinct identities.
 * Organization ownership is always nested inside the authenticated tenant; neither value is caller supplied.
 */
public record ShariaExecutionScope(TenantId tenantId, ProfileScope ownerScope) {
    public ShariaExecutionScope {
        Objects.requireNonNull(tenantId, "tenantId");
        Objects.requireNonNull(ownerScope, "ownerScope");
    }
}
