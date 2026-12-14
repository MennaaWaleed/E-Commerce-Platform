package com.ecommerce.order.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Idempotency retention settings for checkout requests.
 */
@ConfigurationProperties(prefix = "app.idempotency")
public record AppIdempotencyProperties(
        long ttlHours
) {
}
