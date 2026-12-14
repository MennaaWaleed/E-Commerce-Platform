package com.ecommerce.user.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Configuration properties for RabbitMQ event publishing.
 */
@ConfigurationProperties(prefix = "app.rabbit")
public record AppRabbitProperties(
        String exchange,
        String verificationRoutingKey
) {
}
