package com.ecommerce.product.dto;

import com.ecommerce.product.domain.Product;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * Authoritative product pricing and active-state view for internal service calls.
 */
public record BulkProductItemResponse(
        UUID id,
        UUID categoryId,
        String sku,
        String name,
        BigDecimal priceAmount,
        String currency,
        boolean active
) {
    public static BulkProductItemResponse from(Product product) {
        return new BulkProductItemResponse(
                product.getId(),
                product.getCategory().getId(),
                product.getSku(),
                product.getName(),
                product.getPriceAmount(),
                product.getCurrency(),
                product.isActive() && product.getCategory().isActive()
        );
    }
}
