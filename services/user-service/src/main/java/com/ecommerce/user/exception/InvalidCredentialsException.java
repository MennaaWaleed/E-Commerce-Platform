package com.ecommerce.user.exception;

import org.springframework.http.HttpStatus;

/**
 * Thrown when login credentials do not match any user account.
 */
public class InvalidCredentialsException extends ApiException {

    public InvalidCredentialsException() {
        super(HttpStatus.UNAUTHORIZED, "INVALID_CREDENTIALS", "Invalid email or password");
    }
}
