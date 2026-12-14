package com.ecommerce.email.repository;

import com.ecommerce.email.domain.EmailDeliveryLog;
import com.ecommerce.email.domain.EmailDeliveryStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

/**
 * Repository for email delivery logs and eventId deduplication.
 */
public interface EmailDeliveryLogRepository extends JpaRepository<EmailDeliveryLog, UUID> {

    boolean existsByEventIdAndStatus(UUID eventId, EmailDeliveryStatus status);
}
