package com.ecommerce.email.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

/**
 * Persistent notification log keyed by eventId to guarantee idempotent email delivery.
 */
@Entity
@Table(name = "email_delivery_logs")
public class EmailDeliveryLog {

    @Id
    @Column(name = "event_id", nullable = false)
    private UUID eventId;

    @Column(name = "event_type", nullable = false, length = 100)
    private String eventType;

    @Column(name = "recipient_email", nullable = false, length = 255)
    private String recipientEmail;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private EmailDeliveryStatus status;

    @Column(name = "error_message", columnDefinition = "TEXT")
    private String errorMessage;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "sent_at")
    private Instant sentAt;

    protected EmailDeliveryLog() {
    }

    public EmailDeliveryLog(UUID eventId,
                            String eventType,
                            String recipientEmail,
                            EmailDeliveryStatus status,
                            String errorMessage,
                            Instant sentAt) {
        this.eventId = eventId;
        this.eventType = eventType;
        this.recipientEmail = recipientEmail;
        this.status = status;
        this.errorMessage = errorMessage;
        this.sentAt = sentAt;
    }

    @PrePersist
    void onCreate() {
        if (this.createdAt == null) {
            this.createdAt = Instant.now();
        }
    }

    public void markSent(Instant sentAt) {
        this.status = EmailDeliveryStatus.SENT;
        this.errorMessage = null;
        this.sentAt = sentAt;
    }

    public void markFailed(String errorMessage) {
        this.status = EmailDeliveryStatus.FAILED;
        this.errorMessage = errorMessage;
    }

    public UUID getEventId() {
        return eventId;
    }

    public String getEventType() {
        return eventType;
    }

    public String getRecipientEmail() {
        return recipientEmail;
    }

    public EmailDeliveryStatus getStatus() {
        return status;
    }

    public String getErrorMessage() {
        return errorMessage;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getSentAt() {
        return sentAt;
    }
}
