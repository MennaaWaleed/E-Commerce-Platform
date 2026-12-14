package com.ecommerce.order.dto;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * Authoritative cart line view enriched with product pricing and stock availability.
 */
public record CartItemResponse(
        UUID productId,
        String sku,
        String productName,
        BigDecimal unitPrice,
        String currency,
        int quantity,
        BigDecimal lineTotal,
        boolean active,
        Integer availableQty,
        boolean inStock
) {
}
