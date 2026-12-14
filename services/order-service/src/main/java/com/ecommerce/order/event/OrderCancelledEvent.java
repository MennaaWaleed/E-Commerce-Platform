package com.ecommerce.order.event;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Integration event published after an order is cancelled to restore stock and notify the customer.
 */
public record OrderCancelledEvent(
        UUID eventId,
        UUID orderId,
        String orderNumber,
        String reservationKey,
        UUID userId,
        String email,
        String reason,
        List<OrderEventItem> items,
        Instant occurredAt
) {
}
