package com.ecommerce.inventory.consumer;

import com.ecommerce.inventory.service.InventoryService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.amqp.AmqpRejectAndDontRequeueException;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageProperties;
import tools.jackson.databind.ObjectMapper;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class OrderCancellationListenerTest {

    @Mock
    private InventoryService inventoryService;

    private OrderCancellationListener listener;

    @BeforeEach
    void setUp() {
        listener = new OrderCancellationListener(new ObjectMapper(), inventoryService);
    }

    @Test
    void delegatesValidOrderCancelledEvent() {
        UUID eventId = UUID.randomUUID();
        UUID orderId = UUID.randomUUID();
        UUID productId = UUID.randomUUID();
        String json = """
                {"eventId":"%s","orderId":"%s","reservationKey":"checkout-1","items":[{"productId":"%s","quantity":2}]}
                """.formatted(eventId, orderId, productId);
        MessageProperties props = new MessageProperties();
        props.setReceivedRoutingKey("order.cancelled");

        listener.onMessage(new Message(json.getBytes(StandardCharsets.UTF_8), props));

        verify(inventoryService).restoreFromEvent(eq(eventId), eq("order.cancelled"), eq("checkout-1"), eq(orderId), anyList());
    }

    @Test
    void rejectsPoisonPayloadWithoutEventIdToDlq() {
        MessageProperties props = new MessageProperties();
        props.setReceivedRoutingKey("order.cancelled");
        Message message = new Message("{\"orderId\":\"123\"}".getBytes(StandardCharsets.UTF_8), props);

        assertThatThrownBy(() -> listener.onMessage(message))
                .isInstanceOf(AmqpRejectAndDontRequeueException.class);
    }
}
