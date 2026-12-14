package com.ecommerce.order.dto;

import jakarta.validation.constraints.Min;

/**
 * Request to update a cart item quantity.
 */
public record UpdateCartItemRequest(
        @Min(value = 1, message = "quantity must be at least 1")
        int quantity
) {
}
