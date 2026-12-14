package com.ecommerce.order.dto;

import com.ecommerce.order.domain.OrderStatus;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Admin payload to transition an order to the next allowed state.
 */
public record UpdateOrderStatusRequest(
        @NotNull(message = "status is required")
        OrderStatus status,

        @Size(max = 255, message = "reason must not exceed 255 characters")
        String reason
) {
}
