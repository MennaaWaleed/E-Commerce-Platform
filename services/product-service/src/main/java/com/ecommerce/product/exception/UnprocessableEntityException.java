package com.ecommerce.product.exception;

import org.springframework.http.HttpStatus;

/**
 * Thrown for semantically invalid inputs such as negative prices (422).
 */
public class UnprocessableEntityException extends ApiException {

    public UnprocessableEntityException(String code, String message) {
        super(HttpStatus.valueOf(422), code, message);
    }
}
