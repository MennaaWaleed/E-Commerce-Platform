package com.ecommerce.user.event;

import java.time.Instant;
import java.util.UUID;

/**
 * Integration event emitted when a user needs an email verification message.
 */
public record EmailVerificationRequestedEvent(
        UUID eventId,
        UUID userId,
        String email,
        String fullName,
        String verificationToken,
        String verificationUrl,
        Instant expiresAt,
        Instant occurredAt
) {
}
