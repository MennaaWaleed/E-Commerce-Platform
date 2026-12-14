package com.ecommerce.inventory.dto;

import com.ecommerce.inventory.domain.StockItem;

import java.time.Instant;
import java.util.UUID;

/**
 * Admin stock view for a product.
 */
public record StockItemResponse(
        UUID productId,
        int availableQty,
        boolean inStock,
        Instant updatedAt
) {
    public static StockItemResponse from(StockItem item) {
        return new StockItemResponse(
                item.getProductId(),
                item.getAvailableQty(),
                item.getAvailableQty() > 0,
                item.getUpdatedAt()
        );
    }
}
