package com.ecommerce.order.service;

import com.ecommerce.order.client.BulkProductItem;
import com.ecommerce.order.client.InventoryAvailabilityItem;
import com.ecommerce.order.client.InventoryClient;
import com.ecommerce.order.client.ProductClient;
import com.ecommerce.order.domain.Cart;
import com.ecommerce.order.dto.AddCartItemRequest;
import com.ecommerce.order.dto.CartResponse;
import com.ecommerce.order.exception.ConflictException;
import com.ecommerce.order.exception.UnprocessableEntityException;
import com.ecommerce.order.repository.CartRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CartServiceTest {

    @Mock
    private CartRepository cartRepository;

    @Mock
    private ProductClient productClient;

    @Mock
    private InventoryClient inventoryClient;

    private CartService cartService;

    @BeforeEach
    void setUp() {
        cartService = new CartService(cartRepository, productClient, inventoryClient);
    }

    @Test
    void addItemRejectsInactiveProductWith422AndInsufficientStockWith409() {
        UUID userId = UUID.randomUUID();
        UUID productId = UUID.randomUUID();

        when(productClient.fetchProductsBulk(List.of(productId))).thenReturn(Map.of(
                productId, new BulkProductItem(productId, UUID.randomUUID(), "SKU-1", "Item", new BigDecimal("100.00"), "EGP", false)
        ));

        assertThatThrownBy(() -> cartService.addItem(userId, new AddCartItemRequest(productId, 1)))
                .isInstanceOf(UnprocessableEntityException.class);

        when(productClient.fetchProductsBulk(List.of(productId))).thenReturn(Map.of(
                productId, new BulkProductItem(productId, UUID.randomUUID(), "SKU-1", "Item", new BigDecimal("100.00"), "EGP", true)
        ));
        when(cartRepository.findByUserId(userId)).thenReturn(Optional.empty());
        when(inventoryClient.fetchAvailabilityRequired(List.of(productId))).thenReturn(Map.of(
                productId, new InventoryAvailabilityItem(productId, 2, true)
        ));

        assertThatThrownBy(() -> cartService.addItem(userId, new AddCartItemRequest(productId, 3)))
                .isInstanceOf(ConflictException.class);
    }

    @Test
    void addItemComputesAuthoritativeSubtotalInCartView() {
        UUID userId = UUID.randomUUID();
        UUID productId = UUID.randomUUID();
        Cart cart = new Cart(UUID.randomUUID(), userId);

        when(productClient.fetchProductsBulk(List.of(productId))).thenReturn(Map.of(
                productId, new BulkProductItem(productId, UUID.randomUUID(), "SKU-2", "Mouse", new BigDecimal("350.50"), "EGP", true)
        ));
        when(cartRepository.findByUserId(userId)).thenReturn(Optional.of(cart));
        when(inventoryClient.fetchAvailabilityRequired(List.of(productId))).thenReturn(Map.of(
                productId, new InventoryAvailabilityItem(productId, 10, true)
        ));
        when(inventoryClient.fetchAvailabilityOptional(List.of(productId))).thenReturn(Map.of(
                productId, new InventoryAvailabilityItem(productId, 10, true)
        ));
        when(cartRepository.save(any(Cart.class))).thenAnswer(inv -> inv.getArgument(0));

        CartResponse response = cartService.addItem(userId, new AddCartItemRequest(productId, 2));

        assertThat(response.totalItems()).isEqualTo(2);
        assertThat(response.subtotal()).isEqualByComparingTo("701.00");
        assertThat(response.items().get(0).productName()).isEqualTo("Mouse");
    }
}
