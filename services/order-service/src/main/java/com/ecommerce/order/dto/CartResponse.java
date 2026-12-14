package com.ecommerce.order.dto;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

/**
 * Authenticated customer's cart response with authoritative subtotal.
 */
public record CartResponse(
        UUID cartId,
        UUID userId,
        List<CartItemResponse> items,
        int totalItems,
        BigDecimal subtotal,
        String currency
) {
}
