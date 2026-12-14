package com.ecommerce.order.event;

import java.util.UUID;

/**
 * Line item payload shared inside order and inventory integration events.
 */
public record OrderEventItem(
        UUID productId,
        int quantity
) {
}
