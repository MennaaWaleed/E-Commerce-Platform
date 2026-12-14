package com.ecommerce.product.dto;

import com.ecommerce.product.client.InventoryAvailabilityItem;
import com.ecommerce.product.client.InventoryAvailabilityStatus;
import com.ecommerce.product.domain.Product;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/**
 * Product representation combining catalog metadata and optional live inventory availability.
 */
public record ProductResponse(
        UUID id,
        UUID categoryId,
        String categoryName,
        String sku,
        String name,
        String slug,
        String description,
        BigDecimal priceAmount,
        String currency,
        String imageUrl,
        boolean active,
        Integer availableQty,
        Boolean inStock,
        InventoryAvailabilityStatus availabilityStatus,
        Instant createdAt,
        Instant updatedAt
) {
    public static ProductResponse from(Product product, InventoryAvailabilityItem availability) {
        Integer availableQty = availability != null ? availability.availableQty() : null;
        Boolean inStock = availability != null ? availability.inStock() : null;
        InventoryAvailabilityStatus status = availability == null
                ? InventoryAvailabilityStatus.UNKNOWN
                : (availability.inStock() ? InventoryAvailabilityStatus.IN_STOCK : InventoryAvailabilityStatus.OUT_OF_STOCK);

        return new ProductResponse(
                product.getId(),
                product.getCategory().getId(),
                product.getCategory().getName(),
                product.getSku(),
                product.getName(),
                product.getSlug(),
                product.getDescription(),
                product.getPriceAmount(),
                product.getCurrency(),
                product.getImageUrl(),
                product.isActive(),
                availableQty,
                inStock,
                status,
                product.getCreatedAt(),
                product.getUpdatedAt()
        );
    }
}
