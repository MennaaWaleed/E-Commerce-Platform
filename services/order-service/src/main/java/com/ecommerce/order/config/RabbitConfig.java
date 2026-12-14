package com.ecommerce.order.config;

import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.support.converter.JacksonJsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Configures RabbitMQ topic exchange and JSON serialization for order integration events.
 */
@Configuration
public class RabbitConfig {

    public static final String RK_ORDER_CONFIRMED = "order.confirmed";
    public static final String RK_ORDER_CANCELLED = "order.cancelled";
    public static final String RK_ORDER_STATUS_CHANGED = "order.status.changed";
    public static final String RK_INVENTORY_RELEASE_REQUESTED = "inventory.release.requested";

    @Bean
    public TopicExchange ecommerceEventsExchange(AppRabbitProperties rabbitProperties) {
        return new TopicExchange(rabbitProperties.exchange(), true, false);
    }

    @Bean
    public MessageConverter rabbitMessageConverter() {
        return new JacksonJsonMessageConverter();
    }
}
