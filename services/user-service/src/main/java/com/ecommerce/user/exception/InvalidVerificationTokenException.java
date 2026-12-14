package com.ecommerce.user.exception;

import org.springframework.http.HttpStatus;

/**
 * Thrown when an email verification token does not exist or is malformed.
 */
public class InvalidVerificationTokenException extends ApiException {

    public InvalidVerificationTokenException() {
        super(HttpStatus.BAD_REQUEST, "INVALID_VERIFICATION_TOKEN", "Invalid verification token");
    }
}
