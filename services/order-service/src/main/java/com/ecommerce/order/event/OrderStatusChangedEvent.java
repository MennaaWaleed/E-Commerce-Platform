package com.ecommerce.order.event;

import java.time.Instant;
import java.util.UUID;

/**
 * Integration event published after an admin transitions an order status.
 */
public record OrderStatusChangedEvent(
        UUID eventId,
        UUID orderId,
        String orderNumber,
        UUID userId,
        String email,
        String status,
        Instant occurredAt
) {
}
