package com.ecommerce.order.client;

import java.util.UUID;

/**
 * Line item quantity sent to inventory-service reserve endpoint.
 */
public record InventoryReserveItem(
        UUID productId,
        int quantity
) {
}
