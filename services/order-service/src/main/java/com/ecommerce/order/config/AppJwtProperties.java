package com.ecommerce.order.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * JWT verification properties via user-service JWKS or static public key.
 */
@ConfigurationProperties(prefix = "app.jwt")
public record AppJwtProperties(
        String jwkSetUri,
        String publicKeyPem
) {
}
