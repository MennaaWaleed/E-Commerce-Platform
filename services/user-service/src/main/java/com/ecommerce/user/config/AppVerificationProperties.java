package com.ecommerce.user.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Configuration properties for email verification tokens.
 */
@ConfigurationProperties(prefix = "app.verification")
public record AppVerificationProperties(
        long tokenTtlMinutes,
        String baseUrl
) {
}
