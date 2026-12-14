package com.ecommerce.product.client;

import java.util.UUID;

/**
 * Single product stock availability item returned by inventory-service.
 */
public record InventoryAvailabilityItem(
        UUID productId,
        int availableQty,
        boolean inStock
) {
}
