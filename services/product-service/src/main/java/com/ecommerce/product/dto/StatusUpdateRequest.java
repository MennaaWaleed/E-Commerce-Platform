package com.ecommerce.product.dto;

import jakarta.validation.constraints.NotNull;

/**
 * Payload to enable or archive a category or product.
 */
public record StatusUpdateRequest(
        @NotNull(message = "active flag is required")
        Boolean active
) {
}
