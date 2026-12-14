package com.ecommerce.inventory.dto;

import java.util.UUID;

/**
 * Compensating stock release request keyed by reservationKey or orderId.
 */
public record ReleaseInventoryRequest(
        String reservationKey,
        UUID orderId
) {
}
