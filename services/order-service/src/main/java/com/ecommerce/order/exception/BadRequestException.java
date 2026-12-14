package com.ecommerce.order.exception;

import org.springframework.http.HttpStatus;

/**
 * Thrown for malformed or missing required request headers/inputs (400).
 */
public class BadRequestException extends ApiException {

    public BadRequestException(String code, String message) {
        super(HttpStatus.BAD_REQUEST, code, message);
    }
}
