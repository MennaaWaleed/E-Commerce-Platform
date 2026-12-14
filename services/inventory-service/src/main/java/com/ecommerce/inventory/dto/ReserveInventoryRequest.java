package com.ecommerce.inventory.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;

import java.util.List;
import java.util.UUID;

/**
 * Atomic inventory reservation request keyed by an idempotent reservationKey.
 */
public record ReserveInventoryRequest(
        @NotBlank(message = "reservationKey is required")
        @Size(max = 128, message = "reservationKey must not exceed 128 characters")
        String reservationKey,

        UUID orderId,

        @NotEmpty(message = "items must not be empty")
        @Valid
        List<ReserveItemRequest> items
) {
}
