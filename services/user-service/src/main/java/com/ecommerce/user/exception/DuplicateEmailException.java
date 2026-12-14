package com.ecommerce.user.exception;

import org.springframework.http.HttpStatus;

/**
 * Thrown when registration uses an email already present in user_db.
 */
public class DuplicateEmailException extends ApiException {

    public DuplicateEmailException() {
        super(HttpStatus.CONFLICT, "EMAIL_ALREADY_EXISTS", "An account with this email already exists");
    }
}
