package com.ecommerce.email.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Configuration properties for outbound email rendering and sender metadata.
 */
@ConfigurationProperties(prefix = "app.mail")
public record AppMailProperties(
        String fromAddress
) {
}
