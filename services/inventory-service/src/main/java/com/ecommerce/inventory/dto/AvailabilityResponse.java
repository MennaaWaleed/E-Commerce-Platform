package com.ecommerce.inventory.dto;

import java.util.List;

/**
 * Bulk availability lookup response.
 */
public record AvailabilityResponse(List<InventoryAvailabilityItem> items) {
}
