package com.ecommerce.order.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * HTTP client configuration for product-service internal lookups.
 */
@ConfigurationProperties(prefix = "app.product")
public record AppProductProperties(
        String baseUrl,
        int connectTimeoutMs,
        int readTimeoutMs
) {
}
