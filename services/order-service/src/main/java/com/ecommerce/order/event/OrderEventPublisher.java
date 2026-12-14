package com.ecommerce.order.event;

import com.ecommerce.order.config.AppRabbitProperties;
import com.ecommerce.order.config.RabbitConfig;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * Publishes order domain events after DB commit and compensating release events directly on rollback.
 */
@Component
public class OrderEventPublisher {

    private static final Logger log = LoggerFactory.getLogger(OrderEventPublisher.class);

    private final RabbitTemplate rabbitTemplate;
    private final AppRabbitProperties rabbitProperties;

    public OrderEventPublisher(RabbitTemplate rabbitTemplate, AppRabbitProperties rabbitProperties) {
        this.rabbitTemplate = rabbitTemplate;
        this.rabbitProperties = rabbitProperties;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void handleOrderConfirmed(OrderConfirmedEvent event) {
        rabbitTemplate.convertAndSend(rabbitProperties.exchange(), RabbitConfig.RK_ORDER_CONFIRMED, event);
        log.info("Published OrderConfirmedEvent eventId={} orderId={}", event.eventId(), event.orderId());
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void handleOrderCancelled(OrderCancelledEvent event) {
        rabbitTemplate.convertAndSend(rabbitProperties.exchange(), RabbitConfig.RK_ORDER_CANCELLED, event);
        log.info("Published OrderCancelledEvent eventId={} orderId={}", event.eventId(), event.orderId());
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void handleOrderStatusChanged(OrderStatusChangedEvent event) {
        rabbitTemplate.convertAndSend(rabbitProperties.exchange(), RabbitConfig.RK_ORDER_STATUS_CHANGED, event);
        log.info("Published OrderStatusChangedEvent eventId={} orderId={} status={}",
                event.eventId(), event.orderId(), event.status());
    }

    public void publishCompensatingRelease(InventoryReleaseRequestedEvent event) {
        try {
            rabbitTemplate.convertAndSend(rabbitProperties.exchange(), RabbitConfig.RK_INVENTORY_RELEASE_REQUESTED, event);
            log.warn("Published InventoryReleaseRequestedEvent eventId={} reservationKey={}",
                    event.eventId(), event.reservationKey());
        } catch (RuntimeException ex) {
            log.error("Failed to publish InventoryReleaseRequestedEvent reservationKey={}: {}",
                    event.reservationKey(), ex.getMessage());
        }
    }
}
