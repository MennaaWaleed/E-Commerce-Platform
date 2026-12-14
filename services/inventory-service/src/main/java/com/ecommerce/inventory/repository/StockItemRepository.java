package com.ecommerce.inventory.repository;

import com.ecommerce.inventory.domain.StockItem;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Repository for stock_items with pessimistic row-level locking in ascending product_id order.
 */
public interface StockItemRepository extends JpaRepository<StockItem, UUID> {

    List<StockItem> findAllByProductIdIn(Collection<UUID> productIds);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from StockItem s where s.productId = :productId")
    Optional<StockItem> findByProductIdForUpdate(@Param("productId") UUID productId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from StockItem s where s.productId in :productIds order by s.productId asc")
    List<StockItem> findAllByProductIdInForUpdate(@Param("productIds") Collection<UUID> productIds);
}
