package com.ecommerce.inventory.dto;

import java.time.Instant;
import java.util.Map;

/**
 * Structured JSON error response returned across inventory-service endpoints.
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
