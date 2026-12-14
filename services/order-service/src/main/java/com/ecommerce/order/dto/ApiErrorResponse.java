package com.ecommerce.order.dto;

import java.time.Instant;
import java.util.Map;

/**
 * Structured JSON error response returned by order-service.
 */
public record ApiErrorResponse(
        Instant timestamp,
        int status,
        String error,
        String code,
        String message,
        String path,
        Map<String, String> details
) {
}
