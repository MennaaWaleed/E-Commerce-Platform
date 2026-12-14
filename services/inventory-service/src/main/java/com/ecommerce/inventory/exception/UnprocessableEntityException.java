package com.ecommerce.inventory.exception;

import org.springframework.http.HttpStatus;

/**
 * Thrown for semantically invalid stock quantities (422).
 */
public class UnprocessableEntityException extends ApiException {

    public UnprocessableEntityException(String code, String message) {
        super(HttpStatus.valueOf(422), code, message);
    }
}
