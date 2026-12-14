package com.ecommerce.email.service;

import com.ecommerce.email.config.RabbitConfig;
import org.springframework.amqp.AmqpRejectAndDontRequeueException;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.util.UUID;

/**
 * Maps decoupled JSON integration events into rendered email messages.
 */
@Component
public class EmailTemplateRenderer {

    private final ObjectMapper objectMapper;

    public EmailTemplateRenderer(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    public RenderedEmail render(String routingKey, byte[] body) {
        JsonNode root = parseJson(body);
        UUID eventId = parseEventId(root);
        String recipient = firstNonBlank(root, "email", "recipientEmail");
        if (!StringUtils.hasText(recipient)) {
            throw new AmqpRejectAndDontRequeueException("Missing recipient email in event " + eventId);
        }

        return switch (routingKey) {
            case RabbitConfig.RK_VERIFICATION_REQUESTED -> renderVerification(eventId, recipient, root);
            case RabbitConfig.RK_ORDER_CONFIRMED -> renderOrderConfirmed(eventId, recipient, root);
            case RabbitConfig.RK_ORDER_CANCELLED -> renderOrderCancelled(eventId, recipient, root);
            case RabbitConfig.RK_ORDER_STATUS_CHANGED -> renderOrderStatusChanged(eventId, recipient, root);
            default -> throw new AmqpRejectAndDontRequeueException("Unsupported routing key: " + routingKey);
        };
    }

    private RenderedEmail renderVerification(UUID eventId, String recipient, JsonNode root) {
        String fullName = defaultIfBlank(text(root, "fullName"), "Customer");
        String verificationUrl = text(root, "verificationUrl");
        String token = text(root, "verificationToken");
        String expiresAt = defaultIfBlank(text(root, "expiresAt"), "soon");
        if (!StringUtils.hasText(verificationUrl) && !StringUtils.hasText(token)) {
            throw new AmqpRejectAndDontRequeueException("Missing verificationUrl/verificationToken in event " + eventId);
        }

        StringBuilder body = new StringBuilder();
        body.append("Hello ").append(fullName).append(",\n\n")
                .append("Please verify your email address to activate checkout on E-Commerce Platform.\n");
        if (StringUtils.hasText(verificationUrl)) {
            body.append("\nVerification link: ").append(verificationUrl).append('\n');
        }
        if (StringUtils.hasText(token)) {
            body.append("Verification token: ").append(token).append('\n');
        }
        body.append("\nThis token expires at: ").append(expiresAt).append('\n');

        return new RenderedEmail(
                eventId,
                RabbitConfig.RK_VERIFICATION_REQUESTED,
                recipient,
                "Verify your E-Commerce Platform email",
                body.toString()
        );
    }

    private RenderedEmail renderOrderConfirmed(UUID eventId, String recipient, JsonNode root) {
        String orderNumber = defaultIfBlank(text(root, "orderNumber"), "N/A");
        String totalAmount = defaultIfBlank(text(root, "totalAmount"), "0.00");
        String currency = defaultIfBlank(text(root, "currency"), "EGP");
        String body = """
                Hello,

                Your order %s has been confirmed.
                Total: %s %s
                Payment method: Cash on Delivery

                Thank you for shopping with E-Commerce Platform.
                """.formatted(orderNumber, totalAmount, currency);
        return new RenderedEmail(eventId, RabbitConfig.RK_ORDER_CONFIRMED, recipient, "Order Confirmed — " + orderNumber, body);
    }

    private RenderedEmail renderOrderCancelled(UUID eventId, String recipient, JsonNode root) {
        String orderNumber = defaultIfBlank(text(root, "orderNumber"), "N/A");
        String reason = defaultIfBlank(text(root, "reason"), "Cancelled by request");
        String body = """
                Hello,

                Your order %s has been cancelled.
                Reason: %s
                """.formatted(orderNumber, reason);
        return new RenderedEmail(eventId, RabbitConfig.RK_ORDER_CANCELLED, recipient, "Order Cancelled — " + orderNumber, body);
    }

    private RenderedEmail renderOrderStatusChanged(UUID eventId, String recipient, JsonNode root) {
        String orderNumber = defaultIfBlank(text(root, "orderNumber"), "N/A");
        String status = defaultIfBlank(text(root, "status"), "UPDATED");
        String body = """
                Hello,

                Your order %s status has changed to: %s.
                """.formatted(orderNumber, status);
        return new RenderedEmail(
                eventId,
                RabbitConfig.RK_ORDER_STATUS_CHANGED,
                recipient,
                "Order Status Updated — " + orderNumber,
                body
        );
    }

    private JsonNode parseJson(byte[] body) {
        try {
            return objectMapper.readTree(body);
        } catch (Exception ex) {
            throw new AmqpRejectAndDontRequeueException("Malformed JSON notification payload", ex);
        }
    }

    private UUID parseEventId(JsonNode root) {
        String raw = text(root, "eventId");
        if (!StringUtils.hasText(raw)) {
            throw new AmqpRejectAndDontRequeueException("Missing eventId in notification payload");
        }
        try {
            return UUID.fromString(raw.trim());
        } catch (IllegalArgumentException ex) {
            throw new AmqpRejectAndDontRequeueException("Invalid eventId UUID: " + raw, ex);
        }
    }

    private static String firstNonBlank(JsonNode root, String... fields) {
        for (String field : fields) {
            String value = text(root, field);
            if (StringUtils.hasText(value)) {
                return value.trim();
            }
        }
        return null;
    }

    private static String text(JsonNode root, String field) {
        JsonNode node = root.get(field);
        if (node == null || node.isNull()) {
            return null;
        }
        return node.isString() ? node.asString() : node.toString();
    }

    private static String defaultIfBlank(String value, String fallback) {
        return StringUtils.hasText(value) ? value.trim() : fallback;
    }
}
