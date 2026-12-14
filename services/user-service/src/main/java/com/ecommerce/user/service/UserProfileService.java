package com.ecommerce.user.service;

import com.ecommerce.user.domain.User;
import com.ecommerce.user.dto.UserSummary;
import com.ecommerce.user.exception.InvalidCredentialsException;
import com.ecommerce.user.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

/**
 * Provides authenticated user profile lookups.
 */
@Service
public class UserProfileService {

    private final UserRepository userRepository;

    public UserProfileService(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    @Transactional(readOnly = true)
    public UserSummary getCurrentUser(UUID userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(InvalidCredentialsException::new);
        return UserSummary.from(user);
    }
}
