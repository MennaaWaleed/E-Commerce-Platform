package com.ecommerce.user.dto;

import jakarta.validation.constraints.NotBlank;

/**
 * Request payload for email verification.
 */
public record VerifyEmailRequest(
        @NotBlank(message = "Verification token is required")
        String token
) {
}
