package com.ecommerce.order.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * HTTP client configuration for inventory-service reserve/release/availability calls.
 */
@ConfigurationProperties(prefix = "app.inventory")
public record AppInventoryProperties(
        String baseUrl,
        int connectTimeoutMs,
        int readTimeoutMs
) {
}
