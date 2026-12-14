package com.ecommerce.product.dto;

import java.time.Instant;
import java.util.Map;

/**
 * Consistent HTTP error response body.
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
