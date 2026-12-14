package com.ecommerce.product.dto;

import com.ecommerce.product.domain.Category;

import java.time.Instant;
import java.util.UUID;

/**
 * Category representation for storefront and admin responses.
 */
public record CategoryResponse(
        UUID id,
        String name,
        String slug,
        String description,
        boolean active,
        Instant createdAt,
        Instant updatedAt
) {
    public static CategoryResponse from(Category category) {
        return new CategoryResponse(
                category.getId(),
                category.getName(),
                category.getSlug(),
                category.getDescription(),
                category.isActive(),
                category.getCreatedAt(),
                category.getUpdatedAt()
        );
    }
}
