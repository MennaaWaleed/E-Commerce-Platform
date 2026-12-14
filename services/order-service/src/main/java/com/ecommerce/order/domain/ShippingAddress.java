package com.ecommerce.order.domain;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Shipping address snapshot persisted as JSONB on orders.
 */
public record ShippingAddress(
        @NotBlank(message = "fullName is required")
        @Size(max = 150, message = "fullName must not exceed 150 characters")
        String fullName,

        @NotBlank(message = "phone is required")
        @Size(max = 40, message = "phone must not exceed 40 characters")
        String phone,

        @NotBlank(message = "street is required")
        @Size(max = 255, message = "street must not exceed 255 characters")
        String street,

        @NotBlank(message = "city is required")
        @Size(max = 100, message = "city must not exceed 100 characters")
        String city,

        @Size(max = 100, message = "governorate must not exceed 100 characters")
        String governorate,

        @Size(max = 300, message = "notes must not exceed 300 characters")
        String notes
) {
    public ShippingAddress normalized() {
        return new ShippingAddress(
                fullName.trim(),
                phone.trim(),
                street.trim(),
                city.trim(),
                governorate != null && !governorate.isBlank() ? governorate.trim() : null,
                notes != null && !notes.isBlank() ? notes.trim() : null
        );
    }
}
