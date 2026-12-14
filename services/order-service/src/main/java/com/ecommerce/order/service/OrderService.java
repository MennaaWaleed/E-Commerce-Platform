package com.ecommerce.order.service;

import com.ecommerce.order.domain.Order;
import com.ecommerce.order.domain.OrderStatus;
import com.ecommerce.order.dto.CancelOrderRequest;
import com.ecommerce.order.dto.OrderResponse;
import com.ecommerce.order.dto.PagedResponse;
import com.ecommerce.order.dto.UpdateOrderStatusRequest;
import com.ecommerce.order.event.OrderCancelledEvent;
import com.ecommerce.order.event.OrderEventItem;
import com.ecommerce.order.event.OrderStatusChangedEvent;
import com.ecommerce.order.exception.ConflictException;
import com.ecommerce.order.exception.ForbiddenException;
import com.ecommerce.order.exception.ResourceNotFoundException;
import com.ecommerce.order.repository.OrderRepository;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Customer order history/cancellation and admin order state-machine transitions.
 */
@Service
public class OrderService {

    private final OrderRepository orderRepository;
    private final ApplicationEventPublisher domainEventPublisher;

    public OrderService(OrderRepository orderRepository, ApplicationEventPublisher domainEventPublisher) {
        this.orderRepository = orderRepository;
        this.domainEventPublisher = domainEventPublisher;
    }

    @Transactional(readOnly = true)
    public PagedResponse<OrderResponse> listCustomerOrders(UUID userId, int page, int size) {
        int safePage = Math.max(page, 0);
        int safeSize = Math.min(Math.max(size, 1), 100);
        Page<Order> orderPage = orderRepository.findByUserIdOrderByCreatedAtDesc(userId, PageRequest.of(safePage, safeSize));
        return PagedResponse.from(orderPage.map(OrderResponse::from));
    }

    @Transactional(readOnly = true)
    public OrderResponse getCustomerOrder(UUID userId, UUID orderId) {
        Order order = orderRepository.findByIdWithItems(orderId)
                .orElseThrow(() -> new ResourceNotFoundException("ORDER_NOT_FOUND", "Order not found"));
        if (!order.getUserId().equals(userId)) {
            throw new ForbiddenException("FORBIDDEN", "You do not have access to this order");
        }
        return OrderResponse.from(order);
    }

    @Transactional
    public OrderResponse cancelCustomerOrder(UUID userId, UUID orderId, CancelOrderRequest request) {
        Order order = orderRepository.findByIdForUpdate(orderId)
                .orElseThrow(() -> new ResourceNotFoundException("ORDER_NOT_FOUND", "Order not found"));
        if (!order.getUserId().equals(userId)) {
            throw new ForbiddenException("FORBIDDEN", "You do not have access to this order");
        }
        if (!order.getStatus().isCustomerCancellable()) {
            throw new ConflictException(
                    "ORDER_NOT_CANCELLABLE",
                    "Order in status " + order.getStatus() + " cannot be cancelled"
            );
        }
        String reason = (request != null && StringUtils.hasText(request.reason()))
                ? request.reason().trim()
                : "Cancelled by customer";
        return applyCancellation(order, reason);
    }

    @Transactional(readOnly = true)
    public PagedResponse<OrderResponse> listAdminOrders(OrderStatus status, int page, int size) {
        int safePage = Math.max(page, 0);
        int safeSize = Math.min(Math.max(size, 1), 100);
        PageRequest pageable = PageRequest.of(safePage, safeSize);
        Page<Order> orderPage = status != null
                ? orderRepository.findByStatusOrderByCreatedAtDesc(status, pageable)
                : orderRepository.findAllByOrderByCreatedAtDesc(pageable);
        return PagedResponse.from(orderPage.map(OrderResponse::from));
    }

    @Transactional(readOnly = true)
    public OrderResponse getAdminOrder(UUID orderId) {
        Order order = orderRepository.findByIdWithItems(orderId)
                .orElseThrow(() -> new ResourceNotFoundException("ORDER_NOT_FOUND", "Order not found"));
        return OrderResponse.from(order);
    }

    @Transactional
    public OrderResponse updateAdminOrderStatus(UUID orderId, UpdateOrderStatusRequest request) {
        Order order = orderRepository.findByIdForUpdate(orderId)
                .orElseThrow(() -> new ResourceNotFoundException("ORDER_NOT_FOUND", "Order not found"));

        OrderStatus target = request.status();
        if (!order.getStatus().canAdminTransitionTo(target)) {
            throw new ConflictException(
                    "INVALID_ORDER_TRANSITION",
                    "Cannot transition order from " + order.getStatus() + " to " + target
            );
        }

        if (target == OrderStatus.CANCELLED) {
            String reason = StringUtils.hasText(request.reason())
                    ? request.reason().trim()
                    : "Cancelled by admin";
            return applyCancellation(order, reason);
        }

        order.updateStatus(target);
        Order saved = orderRepository.save(order);
        domainEventPublisher.publishEvent(new OrderStatusChangedEvent(
                UUID.randomUUID(),
                saved.getId(),
                saved.getOrderNumber(),
                saved.getUserId(),
                saved.getCustomerEmail(),
                saved.getStatus().name(),
                Instant.now()
        ));
        return OrderResponse.from(saved);
    }

    private OrderResponse applyCancellation(Order order, String reason) {
        order.markCancelled(reason);
        Order saved = orderRepository.save(order);
        List<OrderEventItem> items = saved.getItems().stream()
                .map(i -> new OrderEventItem(i.getProductId(), i.getQuantity()))
                .toList();
        domainEventPublisher.publishEvent(new OrderCancelledEvent(
                UUID.randomUUID(),
                saved.getId(),
                saved.getOrderNumber(),
                saved.getReservationKey(),
                saved.getUserId(),
                saved.getCustomerEmail(),
                saved.getCancelledReason(),
                items,
                Instant.now()
        ));
        return OrderResponse.from(saved);
    }
}
