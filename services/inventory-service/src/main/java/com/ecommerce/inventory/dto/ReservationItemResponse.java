package com.ecommerce.inventory.dto;

import java.util.UUID;

/**
 * Reserved product quantity summary.
 */
public record ReservationItemResponse(
        UUID productId,
        int quantity
) {
}
