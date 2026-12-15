package com.ecommerce.user.dto;

import com.ecommerce.user.domain.User;
import com.ecommerce.user.domain.UserRole;

import java.time.Instant;
import java.util.UUID;

/**
 * Public user representation without sensitive credential fields.
 */
public record UserSummary(
        UUID id,
        String email,
        String fullName,
        String phone,
        UserRole role,
        boolean emailVerified,
        Instant createdAt
) {
    public UserSummary(
            UUID id,
            String email,
            String fullName,
            UserRole role,
            boolean emailVerified,
            Instant createdAt
    ) {
        this(id, email, fullName, null, role, emailVerified, createdAt);
    }

    public static UserSummary from(User user) {
        return new UserSummary(
                user.getId(),
                user.getEmail(),
                user.getFullName(),
                user.getPhone(),
                user.getRole(),
                user.isEmailVerified(),
                user.getCreatedAt()
        );
    }
}
