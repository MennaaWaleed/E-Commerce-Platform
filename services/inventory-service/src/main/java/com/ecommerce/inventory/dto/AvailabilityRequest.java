package com.ecommerce.inventory.dto;

import java.util.List;
import java.util.UUID;

/**
 * Bulk availability lookup request sent by product-service or order-service.
 */
public record AvailabilityRequest(List<UUID> productIds) {
}
