package com.ecommerce.email.service;

import com.ecommerce.email.config.RabbitConfig;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.AmqpRejectAndDontRequeueException;
import tools.jackson.databind.json.JsonMapper;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class EmailTemplateRendererTest {

    private EmailTemplateRenderer renderer;

    @BeforeEach
    void setUp() {
        renderer = new EmailTemplateRenderer(JsonMapper.builder().build());
    }

    @Test
    void rendersVerificationEmailFromEventPayload() {
        UUID eventId = UUID.randomUUID();
        String json = """
                {
                  "eventId": "%s",
                  "email": "alice@example.com",
                  "fullName": "Alice",
                  "verificationToken": "tok-123",
                  "verificationUrl": "http://localhost:8080/api/v1/auth/verify-email?token=tok-123",
                  "expiresAt": "2026-12-15T20:00:00Z"
                }
                """.formatted(eventId);

        RenderedEmail email = renderer.render(RabbitConfig.RK_VERIFICATION_REQUESTED, json.getBytes(StandardCharsets.UTF_8));

        assertThat(email.eventId()).isEqualTo(eventId);
        assertThat(email.recipientEmail()).isEqualTo("alice@example.com");
        assertThat(email.subject()).contains("Verify");
        assertThat(email.body()).contains("Alice").contains("tok-123");
    }

    @Test
    void rendersOrderConfirmedEmail() {
        UUID eventId = UUID.randomUUID();
        String json = """
                {
                  "eventId": "%s",
                  "recipientEmail": "bob@example.com",
                  "orderNumber": "ORD-1001",
                  "totalAmount": "450.00",
                  "currency": "EGP"
                }
                """.formatted(eventId);

        RenderedEmail email = renderer.render(RabbitConfig.RK_ORDER_CONFIRMED, json.getBytes(StandardCharsets.UTF_8));

        assertThat(email.subject()).contains("ORD-1001");
        assertThat(email.body()).contains("450.00 EGP");
    }

    @Test
    void rejectsMissingEventIdOrUnknownRoutingKeyToDlq() {
        byte[] missingId = "{\"email\":\"a@b.com\"}".getBytes(StandardCharsets.UTF_8);
        assertThatThrownBy(() -> renderer.render(RabbitConfig.RK_VERIFICATION_REQUESTED, missingId))
                .isInstanceOf(AmqpRejectAndDontRequeueException.class);

        byte[] unknownRoute = ("{\"eventId\":\"" + UUID.randomUUID() + "\",\"email\":\"a@b.com\"}")
                .getBytes(StandardCharsets.UTF_8);
        assertThatThrownBy(() -> renderer.render("unknown.event", unknownRoute))
                .isInstanceOf(AmqpRejectAndDontRequeueException.class);
    }
}
