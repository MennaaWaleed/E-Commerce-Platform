package com.ecommerce.product.client;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Bulk stock availability client for inventory-service with graceful degradation on failure.
 */
@Component
public class InventoryClient {

    private static final Logger log = LoggerFactory.getLogger(InventoryClient.class);

    private final RestClient inventoryRestClient;

    public InventoryClient(RestClient inventoryRestClient) {
        this.inventoryRestClient = inventoryRestClient;
    }

    public Map<UUID, InventoryAvailabilityItem> fetchAvailability(Collection<UUID> productIds) {
        if (productIds == null || productIds.isEmpty()) {
            return Map.of();
        }
        try {
            AvailabilityResponse response = inventoryRestClient.post()
                    .uri("/internal/inventory/availability")
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(new AvailabilityRequest(List.copyOf(productIds)))
                    .retrieve()
                    .body(AvailabilityResponse.class);
            if (response == null || response.items() == null) {
                return Map.of();
            }
            return response.items().stream()
                    .collect(Collectors.toMap(
                            InventoryAvailabilityItem::productId,
                            Function.identity(),
                            (first, second) -> first
                    ));
        } catch (RuntimeException ex) {
            log.warn("Inventory availability lookup failed; degrading catalog availability gracefully: {}", ex.getMessage());
            return Map.of();
        }
    }

    public record AvailabilityRequest(List<UUID> productIds) {
    }

    public record AvailabilityResponse(List<InventoryAvailabilityItem> items) {
    }
}
