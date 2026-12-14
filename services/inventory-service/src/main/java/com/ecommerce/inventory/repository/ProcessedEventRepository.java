package com.ecommerce.inventory.repository;

import com.ecommerce.inventory.domain.ProcessedEvent;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

/**
 * Repository for deduplicating RabbitMQ events processed by inventory-service.
 */
public interface ProcessedEventRepository extends JpaRepository<ProcessedEvent, UUID> {
}
