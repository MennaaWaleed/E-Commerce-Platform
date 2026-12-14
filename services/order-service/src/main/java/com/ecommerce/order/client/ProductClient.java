package com.ecommerce.order.client;

import com.ecommerce.order.exception.ServiceUnavailableException;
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
 * Internal REST client for authoritative product lookups from product-service.
 */
@Component
public class ProductClient {

    private final RestClient productRestClient;

    public ProductClient(RestClient productRestClient) {
        this.productRestClient = productRestClient;
    }

    public Map<UUID, BulkProductItem> fetchProductsBulk(Collection<UUID> productIds) {
        if (productIds == null || productIds.isEmpty()) {
            return Map.of();
        }
        try {
            BulkProductResponse response = productRestClient.post()
                    .uri("/internal/products/bulk")
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(new BulkProductRequest(List.copyOf(productIds)))
                    .retrieve()
                    .body(BulkProductResponse.class);
            if (response == null || response.items() == null) {
                return Map.of();
            }
            return response.items().stream()
                    .collect(Collectors.toMap(
                            BulkProductItem::id,
                            Function.identity(),
                            (first, second) -> first
                    ));
        } catch (RuntimeException ex) {
            throw new ServiceUnavailableException(
                    "PRODUCT_SERVICE_UNAVAILABLE",
                    "Unable to verify product catalog right now"
            );
        }
    }

    public record BulkProductRequest(List<UUID> productIds) {
    }

    public record BulkProductResponse(List<BulkProductItem> items) {
    }
}
