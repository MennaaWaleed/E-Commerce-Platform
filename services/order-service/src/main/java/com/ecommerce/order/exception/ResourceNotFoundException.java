package com.ecommerce.order.exception;

import org.springframework.http.HttpStatus;

/**
 * Thrown when a cart item, product, or order does not exist (404).
 */
public class ResourceNotFoundException extends ApiException {

    public ResourceNotFoundException(String code, String message) {
        super(HttpStatus.NOT_FOUND, code, message);
    }
}
