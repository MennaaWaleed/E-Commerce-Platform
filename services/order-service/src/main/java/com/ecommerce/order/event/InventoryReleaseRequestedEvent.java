package com.ecommerce.order.event;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Compensating release event published when order persistence fails after inventory reservation.
 */
public record InventoryReleaseRequestedEvent(
        UUID eventId,
        UUID orderId,
        String reservationKey,
        List<OrderEventItem> items,
        Instant occurredAt
) {
}
