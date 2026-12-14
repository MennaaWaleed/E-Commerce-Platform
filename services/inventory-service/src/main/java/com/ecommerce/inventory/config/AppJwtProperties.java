package com.ecommerce.inventory.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Configuration properties for JWT signature verification via user-service JWKS or public key.
 */
@ConfigurationProperties(prefix = "app.jwt")
public record AppJwtProperties(
        String jwkSetUri,
        String publicKeyPem
) {
}
