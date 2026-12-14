package com.ecommerce.inventory.exception;

import org.springframework.http.HttpStatus;

/**
 * Thrown on insufficient stock or reservation state conflicts (409).
 */
public class ConflictException extends ApiException {

    public ConflictException(String code, String message) {
        super(HttpStatus.CONFLICT, code, message);
    }
}
