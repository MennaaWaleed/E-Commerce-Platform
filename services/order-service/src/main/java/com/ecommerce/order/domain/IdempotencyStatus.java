package com.ecommerce.order.domain;

/**
 * Execution state of an idempotency record.
 */
public enum IdempotencyStatus {
    IN_PROGRESS,
    COMPLETED,
    FAILED
}
