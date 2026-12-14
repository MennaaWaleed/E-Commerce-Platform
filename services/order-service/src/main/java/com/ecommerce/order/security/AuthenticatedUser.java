package com.ecommerce.order.security;

import org.springframework.security.oauth2.jwt.Jwt;

import java.util.UUID;

/**
 * Authenticated user claims extracted from a verified RS256 JWT.
 */
public record AuthenticatedUser(
        UUID userId,
        String email,
        String role,
        boolean emailVerified
) {
    public static AuthenticatedUser from(Jwt jwt) {
        UUID userId = UUID.fromString(jwt.getSubject());
        String email = jwt.getClaimAsString("email");
        String role = jwt.getClaimAsString("role");
        Boolean verifiedClaim = jwt.getClaimAsBoolean("emailVerified");
        boolean emailVerified = Boolean.TRUE.equals(verifiedClaim);
        return new AuthenticatedUser(userId, email, role, emailVerified);
    }
}
