package com.ecommerce.order.exception;

import org.springframework.http.HttpStatus;

/**
 * Thrown for stock conflicts, idempotency conflicts, or invalid order transitions (409).
 */
public class ConflictException extends ApiException {

    public ConflictException(String code, String message) {
        super(HttpStatus.CONFLICT, code, message);
    }
}
