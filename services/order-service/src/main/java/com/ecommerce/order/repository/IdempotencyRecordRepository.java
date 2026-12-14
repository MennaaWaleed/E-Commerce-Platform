package com.ecommerce.order.repository;

import com.ecommerce.order.domain.IdempotencyRecord;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

/**
 * Repository for checkout idempotency records in order_db.
 */
public interface IdempotencyRecordRepository extends JpaRepository<IdempotencyRecord, UUID> {

    Optional<IdempotencyRecord> findByUserIdAndIdempotencyKeyAndOperation(
            UUID userId,
            String idempotencyKey,
            String operation
    );
}
