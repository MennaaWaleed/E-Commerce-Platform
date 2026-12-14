package com.ecommerce.order.client;

import com.ecommerce.order.exception.ConflictException;
import com.ecommerce.order.exception.ServiceUnavailableException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Internal REST client for stock availability, atomic reservation, and compensating release.
 */
@Component
public class InventoryClient {

    private static final Logger log = LoggerFactory.getLogger(InventoryClient.class);

    private final RestClient inventoryRestClient;

    public InventoryClient(RestClient inventoryRestClient) {
        this.inventoryRestClient = inventoryRestClient;
    }

    public Map<UUID, InventoryAvailabilityItem> fetchAvailabilityOptional(Collection<UUID> productIds) {
        if (productIds == null || productIds.isEmpty()) {
            return Map.of();
        }
        try {
            return callAvailability(productIds);
        } catch (RuntimeException ex) {
            log.warn("Inventory availability lookup failed during cart view; degrading gracefully: {}", ex.getMessage());
            return Map.of();
        }
    }

    public Map<UUID, InventoryAvailabilityItem> fetchAvailabilityRequired(Collection<UUID> productIds) {
        if (productIds == null || productIds.isEmpty()) {
            return Map.of();
        }
        try {
            return callAvailability(productIds);
        } catch (RuntimeException ex) {
            throw new ServiceUnavailableException(
                    "INVENTORY_SERVICE_UNAVAILABLE",
                    "Unable to verify inventory availability right now"
            );
        }
    }

    public void reserve(String reservationKey, UUID orderId, List<InventoryReserveItem> items) {
        try {
            inventoryRestClient.post()
                    .uri("/internal/inventory/reserve")
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(new ReserveRequest(reservationKey, orderId, items))
                    .retrieve()
                    .toBodilessEntity();
        } catch (RestClientResponseException ex) {
            if (ex.getStatusCode().value() == HttpStatus.CONFLICT.value()) {
                throw new ConflictException("OUT_OF_STOCK", "One or more items are out of stock");
            }
            throw new ServiceUnavailableException(
                    "INVENTORY_RESERVE_FAILED",
                    "Inventory reservation failed with status " + ex.getStatusCode().value()
            );
        } catch (RuntimeException ex) {
            throw new ServiceUnavailableException(
                    "INVENTORY_SERVICE_UNAVAILABLE",
                    "Unable to reserve inventory right now"
            );
        }
    }

    public boolean releaseQuietly(String reservationKey, UUID orderId) {
        try {
            inventoryRestClient.post()
                    .uri("/internal/inventory/release")
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(new ReleaseRequest(reservationKey, orderId))
                    .retrieve()
                    .toBodilessEntity();
            return true;
        } catch (RuntimeException ex) {
            log.error("Compensating HTTP inventory release failed for reservationKey={} orderId={}: {}",
                    reservationKey, orderId, ex.getMessage());
            return false;
        }
    }

    private Map<UUID, InventoryAvailabilityItem> callAvailability(Collection<UUID> productIds) {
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
    }

    public record AvailabilityRequest(List<UUID> productIds) {
    }

    public record AvailabilityResponse(List<InventoryAvailabilityItem> items) {
    }

    public record ReserveRequest(String reservationKey, UUID orderId, List<InventoryReserveItem> items) {
    }

    public record ReleaseRequest(String reservationKey, UUID orderId) {
    }
}
