package com.ecommerce.user.event;

import com.ecommerce.user.config.AppRabbitProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * Publishes user integration events to RabbitMQ after the database transaction commits.
 */
@Component
public class UserEventPublisher {

    private static final Logger log = LoggerFactory.getLogger(UserEventPublisher.class);

    private final RabbitTemplate rabbitTemplate;
    private final AppRabbitProperties rabbitProperties;

    public UserEventPublisher(RabbitTemplate rabbitTemplate, AppRabbitProperties rabbitProperties) {
        this.rabbitTemplate = rabbitTemplate;
        this.rabbitProperties = rabbitProperties;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void handleEmailVerificationRequested(EmailVerificationRequestedEvent event) {
        rabbitTemplate.convertAndSend(
                rabbitProperties.exchange(),
                rabbitProperties.verificationRoutingKey(),
                event
        );
        log.info("Published EmailVerificationRequestedEvent eventId={} userId={}", event.eventId(), event.userId());
    }
}
