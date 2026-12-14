package com.ecommerce.order.event;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Integration event published after order confirmation.
 */
public record OrderConfirmedEvent(
        UUID eventId,
        UUID orderId,
        String orderNumber,
        UUID userId,
        String email,
        BigDecimal totalAmount,
        String currency,
        List<OrderEventItem> items,
        Instant occurredAt
) {
}
