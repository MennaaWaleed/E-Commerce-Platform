package com.ecommerce.product.client;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class InventoryClientTest {

    private MockRestServiceServer mockServer;
    private InventoryClient inventoryClient;

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder().baseUrl("http://inventory-service:8083");
        mockServer = MockRestServiceServer.bindTo(builder).build();
        inventoryClient = new InventoryClient(builder.build());
    }

    @Test
    void returnsEmptyMapWithoutHttpCallWhenProductIdsEmpty() {
        assertThat(inventoryClient.fetchAvailability(List.of())).isEmpty();
        assertThat(inventoryClient.fetchAvailability(null)).isEmpty();
        mockServer.verify();
    }

    @Test
    void mapsBulkInventoryAvailabilityByProductId() {
        UUID p1 = UUID.randomUUID();
        UUID p2 = UUID.randomUUID();

        mockServer.expect(requestTo("http://inventory-service:8083/internal/inventory/availability"))
                .andExpect(method(HttpMethod.POST))
                .andRespond(withSuccess("""
                        {
                          "items": [
                            {"productId": "%s", "availableQty": 5, "inStock": true},
                            {"productId": "%s", "availableQty": 0, "inStock": false}
                          ]
                        }
                        """.formatted(p1, p2), MediaType.APPLICATION_JSON));

        Map<UUID, InventoryAvailabilityItem> result = inventoryClient.fetchAvailability(List.of(p1, p2));

        mockServer.verify();
        assertThat(result).containsKeys(p1, p2);
        assertThat(result.get(p1).availableQty()).isEqualTo(5);
        assertThat(result.get(p1).inStock()).isTrue();
        assertThat(result.get(p2).availableQty()).isEqualTo(0);
        assertThat(result.get(p2).inStock()).isFalse();
    }

    @Test
    void degradesGracefullyWhenInventoryServiceUnavailable() {
        UUID productId = UUID.randomUUID();

        mockServer.expect(requestTo("http://inventory-service:8083/internal/inventory/availability"))
                .andExpect(method(HttpMethod.POST))
                .andRespond(withStatus(HttpStatus.SERVICE_UNAVAILABLE));

        Map<UUID, InventoryAvailabilityItem> result = inventoryClient.fetchAvailability(List.of(productId));

        mockServer.verify();
        assertThat(result).isEmpty();
    }
}
