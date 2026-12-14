package com.ecommerce.order.exception;

import org.springframework.http.HttpStatus;

/**
 * Thrown when a user lacks permission for an action or resource (403).
 */
public class ForbiddenException extends ApiException {

    public ForbiddenException(String code, String message) {
        super(HttpStatus.FORBIDDEN, code, message);
    }
}
