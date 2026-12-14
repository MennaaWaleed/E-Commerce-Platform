package com.ecommerce.order.service;

import com.ecommerce.order.client.BulkProductItem;
import com.ecommerce.order.client.InventoryClient;
import com.ecommerce.order.client.ProductClient;
import com.ecommerce.order.config.AppIdempotencyProperties;
import com.ecommerce.order.domain.Cart;
import com.ecommerce.order.domain.IdempotencyRecord;
import com.ecommerce.order.domain.Order;
import com.ecommerce.order.domain.OrderStatus;
import com.ecommerce.order.domain.ShippingAddress;
import com.ecommerce.order.dto.CheckoutRequest;
import com.ecommerce.order.dto.OrderResponse;
import com.ecommerce.order.event.InventoryReleaseRequestedEvent;
import com.ecommerce.order.event.OrderConfirmedEvent;
import com.ecommerce.order.event.OrderEventPublisher;
import com.ecommerce.order.exception.BadRequestException;
import com.ecommerce.order.exception.ConflictException;
import com.ecommerce.order.exception.ForbiddenException;
import com.ecommerce.order.repository.CartRepository;
import com.ecommerce.order.repository.IdempotencyRecordRepository;
import com.ecommerce.order.repository.OrderRepository;
import com.ecommerce.order.security.AuthenticatedUser;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.SimpleTransactionStatus;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CheckoutServiceTest {

    @Mock
    private CartRepository cartRepository;

    @Mock
    private OrderRepository orderRepository;

    @Mock
    private IdempotencyRecordRepository idempotencyRecordRepository;

    @Mock
    private ProductClient productClient;

    @Mock
    private InventoryClient inventoryClient;

    @Mock
    private ApplicationEventPublisher domainEventPublisher;

    @Mock
    private OrderEventPublisher orderEventPublisher;

    @Mock
    private PlatformTransactionManager transactionManager;

    private CheckoutService checkoutService;
    private ObjectMapper objectMapper;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        lenient().when(transactionManager.getTransaction(any(TransactionDefinition.class)))
                .thenReturn(new SimpleTransactionStatus());
        checkoutService = new CheckoutService(
                cartRepository,
                orderRepository,
                idempotencyRecordRepository,
                productClient,
                inventoryClient,
                domainEventPublisher,
                orderEventPublisher,
                new AppIdempotencyProperties(24),
                objectMapper,
                transactionManager
        );
    }

    @Test
    void rejectsMissingIdempotencyKeyAndUnverifiedUser() {
        ShippingAddress addr = sampleAddress();
        AuthenticatedUser unverified = new AuthenticatedUser(UUID.randomUUID(), "u@example.com", "CUSTOMER", false);

        assertThatThrownBy(() -> checkoutService.checkout(unverified, " ", new CheckoutRequest(addr)))
                .isInstanceOf(BadRequestException.class);

        assertThatThrownBy(() -> checkoutService.checkout(unverified, "key-1", new CheckoutRequest(addr)))
                .isInstanceOf(ForbiddenException.class);
    }

    @Test
    void completesCheckoutClearsCartAndPublishesOrderConfirmedEvent() {
        UUID userId = UUID.randomUUID();
        UUID productId = UUID.randomUUID();
        AuthenticatedUser verified = new AuthenticatedUser(userId, "buyer@example.com", "CUSTOMER", true);
        Cart cart = new Cart(UUID.randomUUID(), userId);
        cart.addOrIncrementItem(productId, 2);

        when(idempotencyRecordRepository.findByUserIdAndIdempotencyKeyAndOperation(userId, "key-ok", "CHECKOUT"))
                .thenReturn(Optional.empty());
        when(idempotencyRecordRepository.saveAndFlush(any(IdempotencyRecord.class)))
                .thenAnswer(inv -> inv.getArgument(0));
        when(idempotencyRecordRepository.findById(any())).thenAnswer(inv -> {
            IdempotencyRecord rec = new IdempotencyRecord(inv.getArgument(0), userId, "key-ok", "CHECKOUT", "hash", Instant.now());
            return Optional.of(rec);
        });
        when(cartRepository.findByUserId(userId)).thenReturn(Optional.of(cart));
        when(productClient.fetchProductsBulk(List.of(productId))).thenReturn(Map.of(
                productId, new BulkProductItem(productId, UUID.randomUUID(), "SKU-1", "Keyboard", new BigDecimal("500.00"), "EGP", true)
        ));
        when(orderRepository.save(any(Order.class))).thenAnswer(inv -> inv.getArgument(0));

        CheckoutService.CheckoutResult result = checkoutService.checkout(verified, "key-ok", new CheckoutRequest(sampleAddress()));

        assertThat(result.httpStatus()).isEqualTo(201);
        assertThat(result.replayed()).isFalse();
        assertThat(result.order().status()).isEqualTo(OrderStatus.CONFIRMED);
        assertThat(result.order().totalAmount()).isEqualByComparingTo("1000.00");
        assertThat(cart.getItems()).isEmpty();
        verify(inventoryClient).reserve(anyString(), any(UUID.class), anyList());
        verify(domainEventPublisher).publishEvent(any(OrderConfirmedEvent.class));
    }

    @Test
    void replaysCompletedIdempotencyKeyAndRejectsPayloadMismatch() throws Exception {
        UUID userId = UUID.randomUUID();
        AuthenticatedUser verified = new AuthenticatedUser(userId, "buyer@example.com", "CUSTOMER", true);
        ShippingAddress addr = sampleAddress();
        String hash = HexFormat.of().formatHex(
                MessageDigest.getInstance("SHA-256").digest(objectMapper.writeValueAsString(addr).getBytes(StandardCharsets.UTF_8))
        );

        OrderResponse cached = new OrderResponse(
                UUID.randomUUID(), "ORD-20261215-12345678", userId, OrderStatus.CONFIRMED,
                new BigDecimal("250.00"), "EGP", addr, null, List.of(), Instant.now(), Instant.now()
        );
        IdempotencyRecord completed = new IdempotencyRecord(UUID.randomUUID(), userId, "key-replay", "CHECKOUT", hash, Instant.now().plusSeconds(3600));
        completed.markCompleted(201, cached, cached.id());

        when(idempotencyRecordRepository.findByUserIdAndIdempotencyKeyAndOperation(userId, "key-replay", "CHECKOUT"))
                .thenReturn(Optional.of(completed));

        CheckoutService.CheckoutResult replay = checkoutService.checkout(verified, "key-replay", new CheckoutRequest(addr));
        assertThat(replay.replayed()).isTrue();
        assertThat(replay.order().orderNumber()).isEqualTo("ORD-20261215-12345678");
        verify(inventoryClient, never()).reserve(anyString(), any(), anyList());

        ShippingAddress differentAddr = new ShippingAddress("Other", "01000000000", "20 Nile St", "Giza", null, null);
        assertThatThrownBy(() -> checkoutService.checkout(verified, "key-replay", new CheckoutRequest(differentAddr)))
                .isInstanceOf(ConflictException.class);
    }

    @Test
    void triggersCompensatingReleaseWhenOrderSaveFailsAfterReserve() {
        UUID userId = UUID.randomUUID();
        UUID productId = UUID.randomUUID();
        AuthenticatedUser verified = new AuthenticatedUser(userId, "buyer@example.com", "CUSTOMER", true);
        Cart cart = new Cart(UUID.randomUUID(), userId);
        cart.addOrIncrementItem(productId, 1);

        when(idempotencyRecordRepository.findByUserIdAndIdempotencyKeyAndOperation(userId, "key-fail", "CHECKOUT"))
                .thenReturn(Optional.empty());
        when(idempotencyRecordRepository.saveAndFlush(any(IdempotencyRecord.class)))
                .thenAnswer(inv -> inv.getArgument(0));
        when(cartRepository.findByUserId(userId)).thenReturn(Optional.of(cart));
        when(productClient.fetchProductsBulk(List.of(productId))).thenReturn(Map.of(
                productId, new BulkProductItem(productId, UUID.randomUUID(), "SKU-1", "Keyboard", new BigDecimal("500.00"), "EGP", true)
        ));
        when(orderRepository.save(any(Order.class))).thenThrow(new RuntimeException("DB write failed"));
        when(inventoryClient.releaseQuietly(anyString(), any(UUID.class))).thenReturn(false);

        assertThatThrownBy(() -> checkoutService.checkout(verified, "key-fail", new CheckoutRequest(sampleAddress())))
                .isInstanceOf(RuntimeException.class);

        verify(inventoryClient).releaseQuietly(anyString(), any(UUID.class));
        verify(orderEventPublisher).publishCompensatingRelease(any(InventoryReleaseRequestedEvent.class));
    }

    private static ShippingAddress sampleAddress() {
        return new ShippingAddress("Sara Ali", "01012345678", "10 Tahrir Sq", "Cairo", "Cairo", null);
    }
}
