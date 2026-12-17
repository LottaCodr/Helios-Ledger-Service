package com.helios.ledger.support;

import com.nimbusds.jose.jwk.source.ImmutableSecret;
import com.nimbusds.jose.proc.SecurityContext;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;

import java.nio.charset.StandardCharsets;
import java.time.Instant;

/**
 * Mints real HS256 tokens the way the identity provider would, so the tests exercise the actual
 * security filter chain instead of a mocked one.
 */
public final class JwtTestTokens {

    /** Must match {@code app.security.jwt.hmac-secret} in application-test.yml. */
    private static final String SECRET = "integration-test-secret-with-at-least-32-bytes";
    private static final String ISSUER = "helios-identity";

    private JwtTestTokens() {
    }

    public static String forTenant(String tenantId, String... scopes) {
        Instant now = Instant.now();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer(ISSUER)
                .subject("user-of-" + tenantId)
                .issuedAt(now)
                .expiresAt(now.plusSeconds(600))
                .claim("tenant_id", tenantId)
                .claim("scope", String.join(" ", scopes))
                .build();
        ImmutableSecret<SecurityContext> secret = new ImmutableSecret<>(SECRET.getBytes(StandardCharsets.UTF_8));
        NimbusJwtEncoder encoder = new NimbusJwtEncoder(secret);
        return encoder.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims))
                .getTokenValue();
    }

    public static String fullAccess(String tenantId) {
        return forTenant(tenantId, "ledger:read", "ledger:write", "ledger:admin");
    }

    public static String readOnly(String tenantId) {
        return forTenant(tenantId, "ledger:read");
    }

    public static String tenantless(String... scopes) {
        Instant now = Instant.now();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer(ISSUER)
                .subject("nobody")
                .issuedAt(now)
                .expiresAt(now.plusSeconds(600))
                .claim("scope", String.join(" ", scopes))
                .build();
        ImmutableSecret<SecurityContext> secret = new ImmutableSecret<>(SECRET.getBytes(StandardCharsets.UTF_8));
        NimbusJwtEncoder encoder = new NimbusJwtEncoder(secret);
        return encoder.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims))
                .getTokenValue();
    }
}
