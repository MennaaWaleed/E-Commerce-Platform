package com.ecommerce.user.exception;

import org.springframework.http.HttpStatus;

/**
 * Thrown when a registration payload attempts to supply a role field.
 */
public class ForbiddenRoleAssignmentException extends ApiException {

    public ForbiddenRoleAssignmentException() {
        super(HttpStatus.BAD_REQUEST, "ROLE_ASSIGNMENT_NOT_ALLOWED", "Role cannot be specified during registration");
    }
}
