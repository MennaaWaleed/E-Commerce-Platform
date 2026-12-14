package com.ecommerce.order.dto;

import jakarta.validation.constraints.Size;

/**
 * Optional reason when a customer cancels an eligible order.
 */
public record CancelOrderRequest(
        @Size(max = 255, message = "reason must not exceed 255 characters")
        String reason
) {
}
