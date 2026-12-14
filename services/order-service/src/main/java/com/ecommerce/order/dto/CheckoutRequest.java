package com.ecommerce.order.dto;

import com.ecommerce.order.domain.ShippingAddress;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;

/**
 * Checkout payload requiring a validated shipping address.
 */
public record CheckoutRequest(
        @NotNull(message = "shippingAddress is required")
        @Valid
        ShippingAddress shippingAddress
) {
}
