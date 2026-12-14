package com.ecommerce.inventory.dto;

import jakarta.validation.constraints.NotNull;

/**
 * Admin payload to set authoritative stock quantity. Negative values are rejected with 422 in service.
 */
public record SetStockRequest(
        @NotNull(message = "availableQty is required")
        Integer availableQty
) {
}
