package com.ecommerce.inventory.repository;

import com.ecommerce.inventory.domain.StockReservation;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Repository for idempotent stock reservation records.
 */
public interface StockReservationRepository extends JpaRepository<StockReservation, UUID> {

    @EntityGraph(attributePaths = "items")
    Optional<StockReservation> findByReservationKey(String reservationKey);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select r from StockReservation r where r.reservationKey = :reservationKey")
    Optional<StockReservation> findByReservationKeyForUpdate(@Param("reservationKey") String reservationKey);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select r from StockReservation r where r.orderId = :orderId order by r.createdAt desc")
    List<StockReservation> findAllByOrderIdForUpdate(@Param("orderId") UUID orderId);
}
