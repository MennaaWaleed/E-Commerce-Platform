package com.ecommerce.user.repository;

import com.ecommerce.user.domain.EmailVerificationToken;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

/**
 * Repository for email verification token persistence.
 */
public interface EmailVerificationTokenRepository extends JpaRepository<EmailVerificationToken, UUID> {

    @Query("select t from EmailVerificationToken t join fetch t.user where t.tokenHash = :tokenHash")
    Optional<EmailVerificationToken> findByTokenHashWithUser(@Param("tokenHash") String tokenHash);

    @Modifying
    @Query("update EmailVerificationToken t set t.usedAt = :usedAt where t.user.id = :userId and t.usedAt is null")
    int invalidateUnusedTokensForUser(@Param("userId") UUID userId, @Param("usedAt") Instant usedAt);
}
