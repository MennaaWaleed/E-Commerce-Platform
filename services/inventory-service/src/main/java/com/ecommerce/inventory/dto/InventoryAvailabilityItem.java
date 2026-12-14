package com.ecommerce.inventory.dto;

import java.util.UUID;

/**
 * Single product stock availability item returned in bulk lookups.
 */
public record InventoryAvailabilityItem(
        UUID productId,
        int availableQty,
        boolean inStock
) {
}
