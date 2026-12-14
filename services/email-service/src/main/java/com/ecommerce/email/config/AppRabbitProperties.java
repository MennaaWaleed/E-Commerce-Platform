package com.ecommerce.email.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Configuration properties for RabbitMQ notification queues and DLQ routing.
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
