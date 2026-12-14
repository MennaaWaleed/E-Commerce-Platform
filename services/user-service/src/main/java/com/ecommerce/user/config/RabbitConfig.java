package com.ecommerce.user.config;

import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.support.converter.JacksonJsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Configures RabbitMQ topic exchange and JSON serialization for user domain events.
 */
@Configuration
public class RabbitConfig {

    @Bean
    public TopicExchange ecommerceEventsExchange(AppRabbitProperties rabbitProperties) {
        return new TopicExchange(rabbitProperties.exchange(), true, false);
    }

    @Bean
    public MessageConverter rabbitMessageConverter() {
        return new JacksonJsonMessageConverter();
    }
}
