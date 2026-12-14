package com.ecommerce.product.dto;

import jakarta.validation.constraints.NotEmpty;

import java.util.List;
import java.util.UUID;

/**
 * Internal bulk product lookup request used by order-service.
 */
public record BulkProductRequest(
        @NotEmpty(message = "productIds must not be empty")
        List<UUID> productIds
) {
}
