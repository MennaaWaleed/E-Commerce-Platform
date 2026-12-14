package com.ecommerce.order.service;

import com.ecommerce.order.domain.Order;
import com.ecommerce.order.domain.OrderStatus;
import com.ecommerce.order.domain.ShippingAddress;
import com.ecommerce.order.dto.CancelOrderRequest;
import com.ecommerce.order.dto.OrderResponse;
import com.ecommerce.order.dto.UpdateOrderStatusRequest;
import com.ecommerce.order.event.OrderCancelledEvent;
import com.ecommerce.order.event.OrderStatusChangedEvent;
import com.ecommerce.order.exception.ConflictException;
import com.ecommerce.order.exception.ForbiddenException;
import com.ecommerce.order.repository.OrderRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;

import java.math.BigDecimal;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class OrderServiceTest {

    @Mock
    private OrderRepository orderRepository;

    @Mock
    private ApplicationEventPublisher domainEventPublisher;

    private OrderService orderService;

    @BeforeEach
    void setUp() {
        orderService = new OrderService(orderRepository, domainEventPublisher);
    }

    @Test
    void customerCancelChecksOwnershipAndStatusRules() {
        UUID ownerId = UUID.randomUUID();
        UUID otherUser = UUID.randomUUID();
        UUID orderId = UUID.randomUUID();
        Order order = sampleOrder(orderId, ownerId, OrderStatus.CONFIRMED);

        when(orderRepository.findByIdForUpdate(orderId)).thenReturn(Optional.of(order));
        when(orderRepository.save(any(Order.class))).thenAnswer(inv -> inv.getArgument(0));

        assertThatThrownBy(() -> orderService.cancelCustomerOrder(otherUser, orderId, null))
                .isInstanceOf(ForbiddenException.class);

        OrderResponse cancelled = orderService.cancelCustomerOrder(ownerId, orderId, new CancelOrderRequest("Changed mind"));
        assertThat(cancelled.status()).isEqualTo(OrderStatus.CANCELLED);
        verify(domainEventPublisher).publishEvent(any(OrderCancelledEvent.class));

        Order shippedOrder = sampleOrder(orderId, ownerId, OrderStatus.SHIPPED);
        when(orderRepository.findByIdForUpdate(orderId)).thenReturn(Optional.of(shippedOrder));

        assertThatThrownBy(() -> orderService.cancelCustomerOrder(ownerId, orderId, null))
                .isInstanceOf(ConflictException.class);
    }

    @Test
    void adminStatusTransitionsEnforceValidStateMachine() {
        UUID orderId = UUID.randomUUID();
        Order order = sampleOrder(orderId, UUID.randomUUID(), OrderStatus.CONFIRMED);
        when(orderRepository.findByIdForUpdate(orderId)).thenReturn(Optional.of(order));
        when(orderRepository.save(any(Order.class))).thenAnswer(inv -> inv.getArgument(0));

        assertThatThrownBy(() -> orderService.updateAdminOrderStatus(orderId, new UpdateOrderStatusRequest(OrderStatus.DELIVERED, null)))
                .isInstanceOf(ConflictException.class);

        OrderResponse processing = orderService.updateAdminOrderStatus(orderId, new UpdateOrderStatusRequest(OrderStatus.PROCESSING, null));
        assertThat(processing.status()).isEqualTo(OrderStatus.PROCESSING);
        verify(domainEventPublisher).publishEvent(any(OrderStatusChangedEvent.class));
    }

    private static Order sampleOrder(UUID orderId, UUID userId, OrderStatus status) {
        Order order = new Order(
                orderId,
                "ORD-20261215-AABBCCDD",
                userId,
                "customer@example.com",
                status,
                new BigDecimal("500.00"),
                "EGP",
                "chk:" + userId + ":k1",
                new ShippingAddress("Sara", "01012345678", "Street 1", "Cairo", null, null)
        );
        order.addItem(UUID.randomUUID(), "Mouse", new BigDecimal("500.00"), 1, new BigDecimal("500.00"));
        return order;
    }
}
