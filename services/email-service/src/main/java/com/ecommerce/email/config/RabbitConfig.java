package com.ecommerce.email.config;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Declares RabbitMQ exchanges, durable notification queue with DLQ routing, and event bindings.
 */
@Configuration
public class RabbitConfig {

    public static final String RK_VERIFICATION_REQUESTED = "user.email.verification.requested";
    public static final String RK_ORDER_CONFIRMED = "order.confirmed";
    public static final String RK_ORDER_CANCELLED = "order.cancelled";
    public static final String RK_ORDER_STATUS_CHANGED = "order.status.changed";

    @Bean
    public TopicExchange ecommerceEventsExchange(AppRabbitProperties props) {
        return new TopicExchange(props.exchange(), true, false);
    }

    @Bean
    public DirectExchange deadLetterExchange(AppRabbitProperties props) {
        return new DirectExchange(props.deadLetterExchange(), true, false);
    }

    @Bean
    public Queue emailNotificationsQueue(AppRabbitProperties props) {
        return QueueBuilder.durable(props.queue())
                .withArgument("x-dead-letter-exchange", props.deadLetterExchange())
                .withArgument("x-dead-letter-routing-key", props.dlqRoutingKey())
                .build();
    }

    @Bean
    public Queue emailNotificationsDlq(AppRabbitProperties props) {
        return QueueBuilder.durable(props.dlq()).build();
    }

    @Bean
    public Binding bindVerificationRequested(Queue emailNotificationsQueue, TopicExchange ecommerceEventsExchange) {
        return BindingBuilder.bind(emailNotificationsQueue).to(ecommerceEventsExchange).with(RK_VERIFICATION_REQUESTED);
    }

    @Bean
    public Binding bindOrderConfirmed(Queue emailNotificationsQueue, TopicExchange ecommerceEventsExchange) {
        return BindingBuilder.bind(emailNotificationsQueue).to(ecommerceEventsExchange).with(RK_ORDER_CONFIRMED);
    }

    @Bean
    public Binding bindOrderCancelled(Queue emailNotificationsQueue, TopicExchange ecommerceEventsExchange) {
        return BindingBuilder.bind(emailNotificationsQueue).to(ecommerceEventsExchange).with(RK_ORDER_CANCELLED);
    }

    @Bean
    public Binding bindOrderStatusChanged(Queue emailNotificationsQueue, TopicExchange ecommerceEventsExchange) {
        return BindingBuilder.bind(emailNotificationsQueue).to(ecommerceEventsExchange).with(RK_ORDER_STATUS_CHANGED);
    }

    @Bean
    public Binding bindDlq(Queue emailNotificationsDlq, DirectExchange deadLetterExchange, AppRabbitProperties props) {
        return BindingBuilder.bind(emailNotificationsDlq).to(deadLetterExchange).with(props.dlqRoutingKey());
    }
}
