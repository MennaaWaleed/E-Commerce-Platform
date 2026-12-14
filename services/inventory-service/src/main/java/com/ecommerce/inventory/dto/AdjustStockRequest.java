package com.ecommerce.inventory.dto;

import jakarta.validation.constraints.NotNull;

/**
 * Admin payload to adjust available stock by a positive or negative delta.
 */
public record AdjustStockRequest(
        @NotNull(message = "delta is required")
        Integer delta
) {
}
