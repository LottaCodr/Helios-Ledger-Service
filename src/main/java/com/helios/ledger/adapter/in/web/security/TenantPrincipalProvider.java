package com.helios.ledger.adapter.in.web.security;

import com.helios.ledger.application.exception.MissingTenantClaimException;
import com.helios.ledger.application.port.out.PrincipalContext;
import com.helios.ledger.application.port.out.PrincipalProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;

/**
 * Reads the caller's tenant from the verified token.
 *
 * <p>The tenant is taken from the token, never from a header or a path — otherwise any caller could
 * read another tenant's ledger by changing a string.
 */
@Component
class TenantPrincipalProvider implements PrincipalProvider {

    private final String tenantClaim;

    TenantPrincipalProvider(@Value("${app.security.jwt.tenant-claim:tenant_id}") String tenantClaim) {
        this.tenantClaim = tenantClaim;
    }

    @Override
    public PrincipalContext current() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (!(authentication instanceof JwtAuthenticationToken jwtAuthentication)) {
            throw new AccessDeniedException("An authenticated bearer token is required");
        }
        String tenantId = jwtAuthentication.getToken().getClaimAsString(tenantClaim);
        if (tenantId == null || tenantId.isBlank()) {
            throw new MissingTenantClaimException(tenantClaim);
        }
        return new PrincipalContext(tenantId, jwtAuthentication.getToken().getSubject());
    }
}
