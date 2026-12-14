package com.ecommerce.user.dto;

/**
 * Authentication response containing signed JWT and user summary.
 */
public record AuthResponse(
        String accessToken,
        String tokenType,
        long expiresInSeconds,
        UserSummary user
) {
}
