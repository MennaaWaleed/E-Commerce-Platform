package com.ecommerce.inventory.config;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Declares RabbitMQ exchanges, durable order-events queue with DLQ routing, and inventory release bindings.
 */
@Configuration
public class RabbitConfig {

    public static final String RK_ORDER_CANCELLED = "order.cancelled";
    public static final String RK_INVENTORY_RELEASE_REQUESTED = "inventory.release.requested";

    @Bean
    public TopicExchange ecommerceEventsExchange(AppRabbitProperties props) {
        return new TopicExchange(props.exchange(), true, false);
    }

    @Bean
    public DirectExchange deadLetterExchange(AppRabbitProperties props) {
        return new DirectExchange(props.deadLetterExchange(), true, false);
    }

    @Bean
    public Queue inventoryOrderEventsQueue(AppRabbitProperties props) {
        return QueueBuilder.durable(props.queue())
                .withArgument("x-dead-letter-exchange", props.deadLetterExchange())
                .withArgument("x-dead-letter-routing-key", props.dlqRoutingKey())
                .build();
    }

    @Bean
    public Queue inventoryOrderEventsDlq(AppRabbitProperties props) {
        return QueueBuilder.durable(props.dlq()).build();
    }

    @Bean
    public Binding bindOrderCancelled(Queue inventoryOrderEventsQueue, TopicExchange ecommerceEventsExchange) {
        return BindingBuilder.bind(inventoryOrderEventsQueue).to(ecommerceEventsExchange).with(RK_ORDER_CANCELLED);
    }

    @Bean
    public Binding bindInventoryReleaseRequested(Queue inventoryOrderEventsQueue, TopicExchange ecommerceEventsExchange) {
        return BindingBuilder.bind(inventoryOrderEventsQueue).to(ecommerceEventsExchange).with(RK_INVENTORY_RELEASE_REQUESTED);
    }

    @Bean
    public Binding bindInventoryDlq(Queue inventoryOrderEventsDlq, DirectExchange deadLetterExchange, AppRabbitProperties props) {
        return BindingBuilder.bind(inventoryOrderEventsDlq).to(deadLetterExchange).with(props.dlqRoutingKey());
    }
}
