package com.ecommerce.product.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Admin payload to create or update a category.
 */
public record CategoryUpsertRequest(
        @NotBlank(message = "Category name is required")
        @Size(max = 120, message = "Category name must not exceed 120 characters")
        String name,

        @Size(max = 140, message = "Category slug must not exceed 140 characters")
        String slug,

        String description,

        Boolean active
) {
}
