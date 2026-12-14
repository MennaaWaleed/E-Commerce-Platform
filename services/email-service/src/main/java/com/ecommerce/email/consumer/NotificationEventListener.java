package com.ecommerce.email.consumer;

import com.ecommerce.email.service.EmailDeliveryService;
import com.ecommerce.email.service.EmailTemplateRenderer;
import com.ecommerce.email.service.RenderedEmail;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

/**
 * Consumes notification events from RabbitMQ and delegates idempotent SMTP delivery.
 */
@Component
public class NotificationEventListener {

    private final EmailTemplateRenderer templateRenderer;
    private final EmailDeliveryService deliveryService;

    public NotificationEventListener(EmailTemplateRenderer templateRenderer, EmailDeliveryService deliveryService) {
        this.templateRenderer = templateRenderer;
        this.deliveryService = deliveryService;
    }

    @RabbitListener(queues = "${app.rabbit.queue}")
    public void onMessage(Message message) {
        String routingKey = message.getMessageProperties().getReceivedRoutingKey();
        RenderedEmail rendered = templateRenderer.render(routingKey, message.getBody());
        deliveryService.deliver(rendered);
    }
}
