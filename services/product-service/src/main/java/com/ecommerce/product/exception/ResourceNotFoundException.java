package com.ecommerce.product.exception;

import org.springframework.http.HttpStatus;

/**
 * Thrown when a category or product is not found or is inactive in storefront queries.
 */
public class ResourceNotFoundException extends ApiException {

    public ResourceNotFoundException(String code, String message) {
        super(HttpStatus.NOT_FOUND, code, message);
    }
}
