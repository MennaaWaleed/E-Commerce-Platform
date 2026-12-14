package com.ecommerce.email.domain;

/**
 * Delivery outcome recorded for event deduplication and audit.
 */
public enum EmailDeliveryStatus {
    SENT,
    FAILED
}
