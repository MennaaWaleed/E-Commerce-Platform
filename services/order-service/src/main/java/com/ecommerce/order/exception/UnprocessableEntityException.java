package com.ecommerce.order.exception;

import org.springframework.http.HttpStatus;

/**
 * Thrown for semantically invalid cart/checkout inputs such as inactive products or empty cart (422).
 */
public class UnprocessableEntityException extends ApiException {

    public UnprocessableEntityException(String code, String message) {
        super(HttpStatus.valueOf(422), code, message);
    }
}
