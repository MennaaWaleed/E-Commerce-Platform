package com.ecommerce.order.exception;

import org.springframework.http.HttpStatus;

/**
 * Thrown when a required downstream service cannot be reached during a synchronous command (503).
 */
public class ServiceUnavailableException extends ApiException {

    public ServiceUnavailableException(String code, String message) {
        super(HttpStatus.SERVICE_UNAVAILABLE, code, message);
    }
}
