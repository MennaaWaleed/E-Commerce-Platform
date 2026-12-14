package com.ecommerce.order.service;

import com.ecommerce.order.client.BulkProductItem;
import com.ecommerce.order.client.InventoryClient;
import com.ecommerce.order.client.InventoryReserveItem;
import com.ecommerce.order.client.ProductClient;
import com.ecommerce.order.config.AppIdempotencyProperties;
import com.ecommerce.order.domain.Cart;
import com.ecommerce.order.domain.CartItem;
import com.ecommerce.order.domain.IdempotencyRecord;
import com.ecommerce.order.domain.IdempotencyStatus;
import com.ecommerce.order.domain.Order;
import com.ecommerce.order.domain.OrderStatus;
import com.ecommerce.order.domain.ShippingAddress;
import com.ecommerce.order.dto.CheckoutRequest;
import com.ecommerce.order.dto.OrderResponse;
import com.ecommerce.order.event.InventoryReleaseRequestedEvent;
import com.ecommerce.order.event.OrderConfirmedEvent;
import com.ecommerce.order.event.OrderEventItem;
import com.ecommerce.order.event.OrderEventPublisher;
import com.ecommerce.order.exception.ApiException;
import com.ecommerce.order.exception.BadRequestException;
import com.ecommerce.order.exception.ConflictException;
import com.ecommerce.order.exception.ForbiddenException;
import com.ecommerce.order.exception.UnprocessableEntityException;
import com.ecommerce.order.repository.CartRepository;
import com.ecommerce.order.repository.IdempotencyRecordRepository;
import com.ecommerce.order.repository.OrderRepository;
import com.ecommerce.order.security.AuthenticatedUser;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.util.StringUtils;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Orchestrates idempotent checkout across product-service, inventory-service, order_db, and RabbitMQ.
 */
@Service
public class CheckoutService {

    private static final String OPERATION_CHECKOUT = "CHECKOUT";
    private static final DateTimeFormatter ORDER_DATE_FMT = DateTimeFormatter.ofPattern("yyyyMMdd").withZone(ZoneOffset.UTC);

    private final CartRepository cartRepository;
    private final OrderRepository orderRepository;
    private final IdempotencyRecordRepository idempotencyRecordRepository;
    private final ProductClient productClient;
    private final InventoryClient inventoryClient;
    private final ApplicationEventPublisher domainEventPublisher;
    private final OrderEventPublisher orderEventPublisher;
    private final AppIdempotencyProperties idempotencyProperties;
    private final ObjectMapper objectMapper;
    private final TransactionTemplate txTemplate;

    public CheckoutService(CartRepository cartRepository,
                           OrderRepository orderRepository,
                           IdempotencyRecordRepository idempotencyRecordRepository,
                           ProductClient productClient,
                           InventoryClient inventoryClient,
                           ApplicationEventPublisher domainEventPublisher,
                           OrderEventPublisher orderEventPublisher,
                           AppIdempotencyProperties idempotencyProperties,
                           ObjectMapper objectMapper,
                           PlatformTransactionManager transactionManager) {
        this.cartRepository = cartRepository;
        this.orderRepository = orderRepository;
        this.idempotencyRecordRepository = idempotencyRecordRepository;
        this.productClient = productClient;
        this.inventoryClient = inventoryClient;
        this.domainEventPublisher = domainEventPublisher;
        this.orderEventPublisher = orderEventPublisher;
        this.idempotencyProperties = idempotencyProperties;
        this.objectMapper = objectMapper;
        this.txTemplate = new TransactionTemplate(transactionManager);
        this.txTemplate.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
    }

    public CheckoutResult checkout(AuthenticatedUser user, String rawIdempotencyKey, CheckoutRequest request) {
        if (!StringUtils.hasText(rawIdempotencyKey)) {
            throw new BadRequestException("MISSING_IDEMPOTENCY_KEY", "Idempotency-Key header is required");
        }
        String idempotencyKey = rawIdempotencyKey.trim();
        if (idempotencyKey.length() > 128) {
            throw new BadRequestException("INVALID_IDEMPOTENCY_KEY", "Idempotency-Key must not exceed 128 characters");
        }
        if (!user.emailVerified()) {
            throw new ForbiddenException("EMAIL_NOT_VERIFIED", "Email must be verified before checkout");
        }

        ShippingAddress address = request.shippingAddress().normalized();
        String requestHash = hashAddress(address);

        IdempotencyAcquireResult acquired = acquireIdempotencyRecord(user.userId(), idempotencyKey, requestHash);
        if (acquired.replayResponse() != null) {
            return new CheckoutResult(acquired.replayStatus(), acquired.replayResponse(), true);
        }

        UUID idempotencyRecordId = acquired.recordId();
        boolean reservedInventory = false;
        UUID orderId = UUID.randomUUID();
        String reservationKey = buildReservationKey(user.userId(), idempotencyKey);
        List<OrderEventItem> reservedEventItems = List.of();

        try {
            List<CartLineSnapshot> cartLines = loadNonEmptyCartLines(user.userId());
            List<UUID> productIds = cartLines.stream().map(CartLineSnapshot::productId).toList();
            Map<UUID, BulkProductItem> products = productClient.fetchProductsBulk(productIds);

            List<PricedLine> pricedLines = new ArrayList<>(cartLines.size());
            List<InventoryReserveItem> reserveItems = new ArrayList<>(cartLines.size());
            List<OrderEventItem> eventItems = new ArrayList<>(cartLines.size());
            BigDecimal totalAmount = BigDecimal.ZERO;
            String currency = "EGP";

            for (CartLineSnapshot line : cartLines) {
                BulkProductItem product = products.get(line.productId());
                if (product == null || !product.active()) {
                    throw new UnprocessableEntityException(
                            "PRODUCT_INACTIVE",
                            "Product " + line.productId() + " is unavailable for checkout"
                    );
                }
                BigDecimal lineTotal = product.priceAmount().multiply(BigDecimal.valueOf(line.quantity()));
                totalAmount = totalAmount.add(lineTotal);
                currency = product.currency();
                pricedLines.add(new PricedLine(line.productId(), product.name(), product.priceAmount(), line.quantity(), lineTotal));
                reserveItems.add(new InventoryReserveItem(line.productId(), line.quantity()));
                eventItems.add(new OrderEventItem(line.productId(), line.quantity()));
            }
            reservedEventItems = eventItems;

            inventoryClient.reserve(reservationKey, orderId, reserveItems);
            reservedInventory = true;

            String finalCurrency = currency;
            BigDecimal finalTotal = totalAmount;
            OrderResponse orderResponse = txTemplate.execute(status -> {
                String orderNumber = generateOrderNumber(orderId);
                Order order = new Order(
                        orderId,
                        orderNumber,
                        user.userId(),
                        user.email(),
                        OrderStatus.CONFIRMED,
                        finalTotal,
                        finalCurrency,
                        reservationKey,
                        address
                );
                for (PricedLine line : pricedLines) {
                    order.addItem(line.productId(), line.productName(), line.unitPrice(), line.quantity(), line.lineTotal());
                }
                Order savedOrder = orderRepository.save(order);

                cartRepository.findByUserId(user.userId()).ifPresent(cart -> {
                    cart.clearItems();
                    cartRepository.save(cart);
                });

                OrderResponse response = OrderResponse.from(savedOrder);
                IdempotencyRecord record = idempotencyRecordRepository.findById(idempotencyRecordId)
                        .orElseThrow(() -> new IllegalStateException("Missing idempotency record " + idempotencyRecordId));
                record.markCompleted(HttpStatus.CREATED.value(), response, savedOrder.getId());
                idempotencyRecordRepository.save(record);

                domainEventPublisher.publishEvent(new OrderConfirmedEvent(
                        UUID.randomUUID(),
                        savedOrder.getId(),
                        savedOrder.getOrderNumber(),
                        savedOrder.getUserId(),
                        savedOrder.getCustomerEmail(),
                        savedOrder.getTotalAmount(),
                        savedOrder.getCurrency(),
                        eventItems,
                        Instant.now()
                ));
                return response;
            });

            return new CheckoutResult(HttpStatus.CREATED.value(), orderResponse, false);
        } catch (RuntimeException ex) {
            if (reservedInventory) {
                boolean released = inventoryClient.releaseQuietly(reservationKey, orderId);
                if (!released) {
                    orderEventPublisher.publishCompensatingRelease(new InventoryReleaseRequestedEvent(
                            UUID.randomUUID(),
                            orderId,
                            reservationKey,
                            reservedEventItems,
                            Instant.now()
                    ));
                }
            }
            int failureStatus = ex instanceof ApiException apiEx ? apiEx.getStatus().value() : HttpStatus.INTERNAL_SERVER_ERROR.value();
            markIdempotencyFailedQuietly(idempotencyRecordId, failureStatus);
            throw ex;
        }
    }

    private IdempotencyAcquireResult acquireIdempotencyRecord(UUID userId, String key, String requestHash) {
        try {
            return txTemplate.execute(status -> {
                var existingOpt = idempotencyRecordRepository.findByUserIdAndIdempotencyKeyAndOperation(
                        userId, key, OPERATION_CHECKOUT
                );
                if (existingOpt.isPresent()) {
                    return handleExistingRecord(existingOpt.get(), requestHash);
                }
                IdempotencyRecord created = new IdempotencyRecord(
                        UUID.randomUUID(),
                        userId,
                        key,
                        OPERATION_CHECKOUT,
                        requestHash,
                        Instant.now().plus(idempotencyProperties.ttlHours(), ChronoUnit.HOURS)
                );
                idempotencyRecordRepository.saveAndFlush(created);
                return new IdempotencyAcquireResult(created.getId(), 0, null);
            });
        } catch (DataIntegrityViolationException concurrentInsert) {
            return txTemplate.execute(status -> {
                IdempotencyRecord existing = idempotencyRecordRepository
                        .findByUserIdAndIdempotencyKeyAndOperation(userId, key, OPERATION_CHECKOUT)
                        .orElseThrow(() -> concurrentInsert);
                return handleExistingRecord(existing, requestHash);
            });
        }
    }

    private IdempotencyAcquireResult handleExistingRecord(IdempotencyRecord existing, String requestHash) {
        if (!existing.getRequestHash().equals(requestHash)) {
            throw new ConflictException(
                    "IDEMPOTENCY_KEY_CONFLICT",
                    "Idempotency-Key was already used with a different checkout payload"
            );
        }
        if (existing.getStatus() == IdempotencyStatus.COMPLETED && existing.getResponseBody() != null) {
            int replayStatus = existing.getResponseStatus() != null ? existing.getResponseStatus() : HttpStatus.CREATED.value();
            return new IdempotencyAcquireResult(existing.getId(), replayStatus, existing.getResponseBody());
        }
        if (existing.getStatus() == IdempotencyStatus.IN_PROGRESS) {
            throw new ConflictException("CHECKOUT_IN_PROGRESS", "A checkout request with this Idempotency-Key is already in progress");
        }
        idempotencyRecordRepository.delete(existing);
        idempotencyRecordRepository.flush();
        IdempotencyRecord retried = new IdempotencyRecord(
                UUID.randomUUID(),
                existing.getUserId(),
                existing.getIdempotencyKey(),
                OPERATION_CHECKOUT,
                requestHash,
                Instant.now().plus(idempotencyProperties.ttlHours(), ChronoUnit.HOURS)
        );
        idempotencyRecordRepository.saveAndFlush(retried);
        return new IdempotencyAcquireResult(retried.getId(), 0, null);
    }

    private List<CartLineSnapshot> loadNonEmptyCartLines(UUID userId) {
        return txTemplate.execute(status -> {
            Cart cart = cartRepository.findByUserId(userId).orElse(null);
            if (cart == null || cart.getItems().isEmpty()) {
                throw new UnprocessableEntityException("EMPTY_CART", "Cannot checkout with an empty cart");
            }
            return cart.getItems().stream()
                    .map(item -> new CartLineSnapshot(item.getProductId(), item.getQuantity()))
                    .toList();
        });
    }

    private void markIdempotencyFailedQuietly(UUID recordId, int statusCode) {
        try {
            txTemplate.executeWithoutResult(status ->
                    idempotencyRecordRepository.findById(recordId).ifPresent(record -> {
                        if (record.getStatus() == IdempotencyStatus.IN_PROGRESS) {
                            record.markFailed(statusCode);
                            idempotencyRecordRepository.save(record);
                        }
                    })
            );
        } catch (RuntimeException ignored) {
        }
    }

    private String hashAddress(ShippingAddress address) {
        try {
            String json = objectMapper.writeValueAsString(address);
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(json.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (Exception ex) {
            throw new IllegalStateException("Failed to hash checkout payload", ex);
        }
    }

    private String buildReservationKey(UUID userId, String idempotencyKey) {
        String candidate = "chk:" + userId + ":" + idempotencyKey;
        if (candidate.length() <= 128) {
            return candidate;
        }
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(candidate.getBytes(StandardCharsets.UTF_8));
            return "chk:" + userId + ":" + HexFormat.of().formatHex(digest);
        } catch (Exception ex) {
            throw new IllegalStateException("Failed to derive reservation key", ex);
        }
    }

    private static String generateOrderNumber(UUID orderId) {
        String datePart = ORDER_DATE_FMT.format(Instant.now());
        String suffix = orderId.toString().replace("-", "").substring(0, 8).toUpperCase();
        return "ORD-" + datePart + "-" + suffix;
    }

    public record CheckoutResult(int httpStatus, OrderResponse order, boolean replayed) {
    }

    private record IdempotencyAcquireResult(UUID recordId, int replayStatus, OrderResponse replayResponse) {
    }

    private record CartLineSnapshot(UUID productId, int quantity) {
    }

    private record PricedLine(UUID productId, String productName, BigDecimal unitPrice, int quantity, BigDecimal lineTotal) {
    }
}
