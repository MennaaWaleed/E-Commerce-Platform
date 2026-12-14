package com.ecommerce.product.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Configuration properties for internal inventory-service HTTP calls.
 */
@ConfigurationProperties(prefix = "app.inventory")
public record AppInventoryProperties(
        String baseUrl,
        int connectTimeoutMs,
        int readTimeoutMs
) {
}
