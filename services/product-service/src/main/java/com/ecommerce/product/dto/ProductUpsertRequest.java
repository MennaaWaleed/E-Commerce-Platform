package com.ecommerce.product.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * Admin payload to create or update a product. Negative price is validated in service to return 422.
 */
public record ProductUpsertRequest(
        @NotNull(message = "categoryId is required")
        UUID categoryId,

        @NotBlank(message = "SKU is required")
        @Size(max = 64, message = "SKU must not exceed 64 characters")
        String sku,

        @NotBlank(message = "Product name is required")
        @Size(max = 200, message = "Product name must not exceed 200 characters")
        String name,

        @Size(max = 220, message = "Product slug must not exceed 220 characters")
        String slug,

        String description,

        @NotNull(message = "priceAmount is required")
        BigDecimal priceAmount,

        @Size(min = 3, max = 3, message = "currency must be a 3-letter ISO code")
        String currency,

        @Size(max = 500, message = "imageUrl must not exceed 500 characters")
        String imageUrl,

        Boolean active
) {
}
