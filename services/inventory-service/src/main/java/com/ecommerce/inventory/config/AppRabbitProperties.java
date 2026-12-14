package com.ecommerce.inventory.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * RabbitMQ exchange and queue configuration for inventory-service.
 */
@ConfigurationProperties(prefix = "app.rabbit")
public record AppRabbitProperties(
        String exchange,
        String deadLetterExchange,
        String queue,
        String dlq,
        String dlqRoutingKey
) {
}
