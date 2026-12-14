package com.ecommerce.gateway.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * JWT verification properties for the API Gateway.
 */
@ConfigurationProperties(prefix = "app.jwt")
public record AppJwtProperties(
        String jwkSetUri,
        String publicKeyPem
) {
}
