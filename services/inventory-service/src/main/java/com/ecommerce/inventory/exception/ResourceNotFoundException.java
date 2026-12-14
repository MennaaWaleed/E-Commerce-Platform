package com.ecommerce.inventory.exception;

import org.springframework.http.HttpStatus;

/**
 * Thrown when a requested stock record or reservation does not exist (404).
 */
public class ResourceNotFoundException extends ApiException {

    public ResourceNotFoundException(String code, String message) {
        super(HttpStatus.NOT_FOUND, code, message);
    }
}
