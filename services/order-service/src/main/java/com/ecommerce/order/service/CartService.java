package com.ecommerce.order.service;

import com.ecommerce.order.client.BulkProductItem;
import com.ecommerce.order.client.InventoryAvailabilityItem;
import com.ecommerce.order.client.InventoryClient;
import com.ecommerce.order.client.ProductClient;
import com.ecommerce.order.domain.Cart;
import com.ecommerce.order.domain.CartItem;
import com.ecommerce.order.dto.AddCartItemRequest;
import com.ecommerce.order.dto.CartItemResponse;
import com.ecommerce.order.dto.CartResponse;
import com.ecommerce.order.dto.UpdateCartItemRequest;
import com.ecommerce.order.exception.ConflictException;
import com.ecommerce.order.exception.ResourceNotFoundException;
import com.ecommerce.order.exception.UnprocessableEntityException;
import com.ecommerce.order.repository.CartRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Manages customer shopping carts using authoritative product prices and stock availability.
 */
@Service
public class CartService {

    private static final String DEFAULT_CURRENCY = "EGP";

    private final CartRepository cartRepository;
    private final ProductClient productClient;
    private final InventoryClient inventoryClient;

    public CartService(CartRepository cartRepository, ProductClient productClient, InventoryClient inventoryClient) {
        this.cartRepository = cartRepository;
        this.productClient = productClient;
        this.inventoryClient = inventoryClient;
    }

    @Transactional(readOnly = true)
    public CartResponse getCart(UUID userId) {
        Cart cart = cartRepository.findByUserId(userId).orElse(null);
        if (cart == null || cart.getItems().isEmpty()) {
            return new CartResponse(
                    cart != null ? cart.getId() : null,
                    userId,
                    List.of(),
                    0,
                    BigDecimal.ZERO.setScale(2),
                    DEFAULT_CURRENCY
            );
        }

        List<UUID> productIds = cart.getItems().stream().map(CartItem::getProductId).toList();
        Map<UUID, BulkProductItem> products = productClient.fetchProductsBulk(productIds);
        Map<UUID, InventoryAvailabilityItem> availability = inventoryClient.fetchAvailabilityOptional(productIds);

        List<CartItemResponse> itemResponses = new ArrayList<>(cart.getItems().size());
        BigDecimal subtotal = BigDecimal.ZERO;
        int totalItems = 0;
        String currency = DEFAULT_CURRENCY;

        for (CartItem cartItem : cart.getItems()) {
            BulkProductItem product = products.get(cartItem.getProductId());
            InventoryAvailabilityItem stock = availability.get(cartItem.getProductId());

            String sku = product != null ? product.sku() : "UNKNOWN";
            String name = product != null ? product.name() : "Unavailable Product";
            BigDecimal unitPrice = product != null ? product.priceAmount() : BigDecimal.ZERO.setScale(2);
            String itemCurrency = product != null ? product.currency() : DEFAULT_CURRENCY;
            boolean active = product != null && product.active();
            if (product != null) {
                currency = itemCurrency;
            }

            BigDecimal lineTotal = unitPrice.multiply(BigDecimal.valueOf(cartItem.getQuantity()));
            subtotal = subtotal.add(lineTotal);
            totalItems += cartItem.getQuantity();

            Integer availableQty = stock != null ? stock.availableQty() : null;
            boolean inStock = stock != null ? stock.inStock() : false;

            itemResponses.add(new CartItemResponse(
                    cartItem.getProductId(),
                    sku,
                    name,
                    unitPrice,
                    itemCurrency,
                    cartItem.getQuantity(),
                    lineTotal,
                    active,
                    availableQty,
                    inStock
            ));
        }

        return new CartResponse(cart.getId(), userId, itemResponses, totalItems, subtotal, currency);
    }

    @Transactional
    public CartResponse addItem(UUID userId, AddCartItemRequest request) {
        BulkProductItem product = requireActiveProduct(request.productId());

        Cart cart = cartRepository.findByUserId(userId)
                .orElseGet(() -> new Cart(UUID.randomUUID(), userId));
        int currentQty = cart.findItem(request.productId()).map(CartItem::getQuantity).orElse(0);
        int desiredQty = Math.addExact(currentQty, request.quantity());

        ensureStockAvailable(product.id(), desiredQty);

        cart.addOrIncrementItem(request.productId(), request.quantity());
        cartRepository.save(cart);
        return getCart(userId);
    }

    @Transactional
    public CartResponse updateItem(UUID userId, UUID productId, UpdateCartItemRequest request) {
        Cart cart = cartRepository.findByUserId(userId)
                .orElseThrow(() -> new ResourceNotFoundException("CART_ITEM_NOT_FOUND", "Cart item not found"));
        CartItem item = cart.findItem(productId)
                .orElseThrow(() -> new ResourceNotFoundException("CART_ITEM_NOT_FOUND", "Cart item not found"));

        requireActiveProduct(productId);
        ensureStockAvailable(productId, request.quantity());

        item.setQuantity(request.quantity());
        cartRepository.save(cart);
        return getCart(userId);
    }

    @Transactional
    public CartResponse removeItem(UUID userId, UUID productId) {
        Cart cart = cartRepository.findByUserId(userId)
                .orElseThrow(() -> new ResourceNotFoundException("CART_ITEM_NOT_FOUND", "Cart item not found"));
        CartItem item = cart.findItem(productId)
                .orElseThrow(() -> new ResourceNotFoundException("CART_ITEM_NOT_FOUND", "Cart item not found"));

        cart.getItems().remove(item);
        cartRepository.save(cart);
        return getCart(userId);
    }

    @Transactional
    public CartResponse clearCart(UUID userId) {
        cartRepository.findByUserId(userId).ifPresent(cart -> {
            cart.clearItems();
            cartRepository.save(cart);
        });
        return getCart(userId);
    }

    private BulkProductItem requireActiveProduct(UUID productId) {
        BulkProductItem product = productClient.fetchProductsBulk(List.of(productId)).get(productId);
        if (product == null) {
            throw new ResourceNotFoundException("PRODUCT_NOT_FOUND", "Product not found");
        }
        if (!product.active()) {
            throw new UnprocessableEntityException("PRODUCT_INACTIVE", "Product is not active");
        }
        return product;
    }

    private void ensureStockAvailable(UUID productId, int desiredQty) {
        InventoryAvailabilityItem stock = inventoryClient.fetchAvailabilityRequired(List.of(productId)).get(productId);
        int availableQty = stock != null ? stock.availableQty() : 0;
        if (availableQty < desiredQty) {
            throw new ConflictException(
                    "INSUFFICIENT_STOCK",
                    "Requested quantity (" + desiredQty + ") exceeds available stock (" + availableQty + ")"
            );
        }
    }
}
