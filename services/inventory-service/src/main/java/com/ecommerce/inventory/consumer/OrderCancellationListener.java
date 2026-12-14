package com.ecommerce.inventory.consumer;

import com.ecommerce.inventory.dto.ReserveItemRequest;
import com.ecommerce.inventory.service.InventoryService;
import org.springframework.amqp.AmqpRejectAndDontRequeueException;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Consumes order cancellation and release events from RabbitMQ to restore stock idempotently.
 */
@Component
public class OrderCancellationListener {

    private final ObjectMapper objectMapper;
    private final InventoryService inventoryService;

    public OrderCancellationListener(ObjectMapper objectMapper, InventoryService inventoryService) {
        this.objectMapper = objectMapper;
        this.inventoryService = inventoryService;
    }

    @RabbitListener(queues = "${app.rabbit.queue}")
    public void onMessage(Message message) {
        String routingKey = message.getMessageProperties().getReceivedRoutingKey();
        JsonNode root = parseJson(message.getBody());
        UUID eventId = parseRequiredUuid(root, "eventId");
        String reservationKey = text(root, "reservationKey");
        UUID orderId = parseOptionalUuid(root, "orderId");
        List<ReserveItemRequest> items = parseItems(root.get("items"));

        if (!StringUtils.hasText(reservationKey) && orderId == null && items.isEmpty()) {
            throw new AmqpRejectAndDontRequeueException(
                    "Missing reservationKey, orderId, and items in inventory release event " + eventId
            );
        }

        String eventType = StringUtils.hasText(routingKey) ? routingKey : "order.cancelled";
        inventoryService.restoreFromEvent(eventId, eventType, reservationKey, orderId, items);
    }

    private JsonNode parseJson(byte[] body) {
        try {
            return objectMapper.readTree(body);
        } catch (Exception ex) {
            throw new AmqpRejectAndDontRequeueException("Malformed JSON inventory event payload", ex);
        }
    }

    private static UUID parseRequiredUuid(JsonNode root, String field) {
        String raw = text(root, field);
        if (!StringUtils.hasText(raw)) {
            throw new AmqpRejectAndDontRequeueException("Missing " + field + " in inventory event payload");
        }
        try {
            return UUID.fromString(raw.trim());
        } catch (IllegalArgumentException ex) {
            throw new AmqpRejectAndDontRequeueException("Invalid " + field + " UUID: " + raw, ex);
        }
    }

    private static UUID parseOptionalUuid(JsonNode root, String field) {
        String raw = text(root, field);
        if (!StringUtils.hasText(raw)) {
            return null;
        }
        try {
            return UUID.fromString(raw.trim());
        } catch (IllegalArgumentException ex) {
            throw new AmqpRejectAndDontRequeueException("Invalid " + field + " UUID: " + raw, ex);
        }
    }

    private static List<ReserveItemRequest> parseItems(JsonNode itemsNode) {
        if (itemsNode == null || itemsNode.isNull()) {
            return List.of();
        }
        if (!itemsNode.isArray()) {
            throw new AmqpRejectAndDontRequeueException("Invalid items array in inventory event payload");
        }
        List<ReserveItemRequest> items = new ArrayList<>();
        for (JsonNode node : itemsNode) {
            UUID productId = parseRequiredUuid(node, "productId");
            JsonNode qtyNode = node.get("quantity");
            if (qtyNode == null || !qtyNode.canConvertToInt() || qtyNode.asInt() <= 0) {
                throw new AmqpRejectAndDontRequeueException("Invalid item quantity in inventory event payload");
            }
            items.add(new ReserveItemRequest(productId, qtyNode.asInt()));
        }
        return items;
    }

    private static String text(JsonNode root, String field) {
        JsonNode node = root.get(field);
        if (node == null || node.isNull()) {
            return null;
        }
        return node.isString() ? node.asString() : node.toString();
    }
}
