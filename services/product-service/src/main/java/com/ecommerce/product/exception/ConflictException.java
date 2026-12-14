package com.ecommerce.product.exception;

import org.springframework.http.HttpStatus;

/**
 * Thrown when a unique slug or SKU conflicts with an existing record.
 */
public class ConflictException extends ApiException {

    public ConflictException(String code, String message) {
        super(HttpStatus.CONFLICT, code, message);
    }
}
