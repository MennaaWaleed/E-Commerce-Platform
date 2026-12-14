package com.ecommerce.user.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Configuration properties for RS256 JWT issuance and verification.
 */
@ConfigurationProperties(prefix = "app.jwt")
public record AppJwtProperties(
        String issuer,
        long accessTokenTtlMinutes,
        String keyId,
        String privateKeyPem,
        String publicKeyPem,
        boolean allowEphemeral
) {
}
