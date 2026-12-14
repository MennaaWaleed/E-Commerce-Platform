package com.ecommerce.user.exception;

import org.springframework.http.HttpStatus;

/**
 * Thrown when a verification token has already been used or has expired.
 */
public class ExpiredOrUsedVerificationTokenException extends ApiException {

    public ExpiredOrUsedVerificationTokenException(String message) {
        super(HttpStatus.GONE, "VERIFICATION_TOKEN_EXPIRED_OR_USED", message);
    }
}
