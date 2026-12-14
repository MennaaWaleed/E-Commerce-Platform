package com.ecommerce.order.client;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * Authoritative product metadata returned by product-service internal bulk lookup.
 */
public record BulkProductItem(
        UUID id,
        UUID categoryId,
        String sku,
        String name,
        BigDecimal priceAmount,
        String currency,
        boolean active
) {
}
