package com.ecommerce.email.service;

import java.util.UUID;

/**
 * Rendered email payload extracted from an integration event.
 */
public record RenderedEmail(
        UUID eventId,
        String eventType,
        String recipientEmail,
        String subject,
        String body
) {
}
