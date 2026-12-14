package com.ecommerce.order.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * RabbitMQ exchange configuration for order domain events.
 */
@ConfigurationProperties(prefix = "app.rabbit")
public record AppRabbitProperties(
        String exchange
) {
}
