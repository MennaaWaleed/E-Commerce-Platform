package com.ecommerce.inventory.service;

import com.ecommerce.inventory.domain.ProcessedEvent;
import com.ecommerce.inventory.domain.ReservationStatus;
import com.ecommerce.inventory.domain.StockItem;
import com.ecommerce.inventory.domain.StockReservation;
import com.ecommerce.inventory.domain.StockReservationItem;
import com.ecommerce.inventory.dto.InventoryAvailabilityItem;
import com.ecommerce.inventory.dto.ReleaseInventoryRequest;
import com.ecommerce.inventory.dto.ReservationResponse;
import com.ecommerce.inventory.dto.ReserveInventoryRequest;
import com.ecommerce.inventory.dto.ReserveItemRequest;
import com.ecommerce.inventory.exception.ConflictException;
import com.ecommerce.inventory.exception.ResourceNotFoundException;
import com.ecommerce.inventory.exception.UnprocessableEntityException;
import com.ecommerce.inventory.repository.ProcessedEventRepository;
import com.ecommerce.inventory.repository.StockItemRepository;
import com.ecommerce.inventory.repository.StockReservationRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Core stock availability, atomic pessimistic-locked reservation, and idempotent release logic.
 */
@Service
public class InventoryService {

    private static final Logger log = LoggerFactory.getLogger(InventoryService.class);
    private static final Comparator<UUID> CANONICAL_UUID_ORDER = Comparator.comparing(UUID::toString);

    private final StockItemRepository stockItemRepository;
    private final StockReservationRepository stockReservationRepository;
    private final ProcessedEventRepository processedEventRepository;

    public InventoryService(StockItemRepository stockItemRepository,
                            StockReservationRepository stockReservationRepository,
                            ProcessedEventRepository processedEventRepository) {
        this.stockItemRepository = stockItemRepository;
        this.stockReservationRepository = stockReservationRepository;
        this.processedEventRepository = processedEventRepository;
    }

    @Transactional(readOnly = true)
    public List<InventoryAvailabilityItem> getAvailability(List<UUID> productIds) {
        if (productIds == null || productIds.isEmpty()) {
            return List.of();
        }
        Set<UUID> uniqueIds = new LinkedHashSet<>(productIds);
        Map<UUID, StockItem> itemsByProductId = stockItemRepository.findAllByProductIdIn(uniqueIds).stream()
                .collect(Collectors.toMap(StockItem::getProductId, Function.identity()));

        List<InventoryAvailabilityItem> results = new ArrayList<>(uniqueIds.size());
        for (UUID productId : uniqueIds) {
            StockItem item = itemsByProductId.get(productId);
            int availableQty = item != null ? item.getAvailableQty() : 0;
            results.add(new InventoryAvailabilityItem(productId, availableQty, availableQty > 0));
        }
        return results;
    }

    @Transactional
    public ReservationResponse reserve(ReserveInventoryRequest request) {
        String reservationKey = request.reservationKey().trim();
        Optional<StockReservation> fastPath = stockReservationRepository.findByReservationKey(reservationKey);
        if (fastPath.isPresent()) {
            return existingReservationResponse(fastPath.get());
        }

        Map<UUID, Integer> aggregated = aggregateInAscendingOrder(request.items());
        List<StockItem> lockedItems = stockItemRepository.findAllByProductIdInForUpdate(aggregated.keySet());

        Optional<StockReservation> postLockExisting = stockReservationRepository.findByReservationKey(reservationKey);
        if (postLockExisting.isPresent()) {
            return existingReservationResponse(postLockExisting.get());
        }

        Map<UUID, StockItem> stockByProductId = lockedItems.stream()
                .collect(Collectors.toMap(StockItem::getProductId, Function.identity()));

        for (Map.Entry<UUID, Integer> entry : aggregated.entrySet()) {
            UUID productId = entry.getKey();
            int requestedQty = entry.getValue();
            StockItem stockItem = stockByProductId.get(productId);
            if (stockItem == null || stockItem.getAvailableQty() < requestedQty) {
                throw new ConflictException(
                        "OUT_OF_STOCK",
                        "Insufficient stock for product " + productId
                );
            }
        }

        for (Map.Entry<UUID, Integer> entry : aggregated.entrySet()) {
            stockByProductId.get(entry.getKey()).deduct(entry.getValue());
        }
        stockItemRepository.saveAll(lockedItems);

        StockReservation reservation = new StockReservation(UUID.randomUUID(), reservationKey, request.orderId());
        for (Map.Entry<UUID, Integer> entry : aggregated.entrySet()) {
            reservation.addItem(entry.getKey(), entry.getValue());
        }
        StockReservation saved = stockReservationRepository.save(reservation);
        return ReservationResponse.from(saved);
    }

    @Transactional
    public ReservationResponse release(ReleaseInventoryRequest request) {
        if (request == null || (!StringUtils.hasText(request.reservationKey()) && request.orderId() == null)) {
            throw new UnprocessableEntityException(
                    "INVALID_RELEASE_REQUEST",
                    "Either reservationKey or orderId is required"
            );
        }

        if (StringUtils.hasText(request.reservationKey())) {
            StockReservation reservation = stockReservationRepository
                    .findByReservationKeyForUpdate(request.reservationKey().trim())
                    .orElseThrow(() -> new ResourceNotFoundException("RESERVATION_NOT_FOUND", "Reservation not found"));
            return releaseReservation(reservation);
        }

        List<StockReservation> reservations = stockReservationRepository.findAllByOrderIdForUpdate(request.orderId());
        if (reservations.isEmpty()) {
            throw new ResourceNotFoundException("RESERVATION_NOT_FOUND", "Reservation not found for order");
        }
        ReservationResponse response = null;
        for (StockReservation reservation : reservations) {
            response = releaseReservation(reservation);
        }
        return response;
    }

    @Transactional
    public void restoreFromEvent(UUID eventId,
                                 String eventType,
                                 String reservationKey,
                                 UUID orderId,
                                 List<ReserveItemRequest> fallbackItems) {
        if (processedEventRepository.existsById(eventId)) {
            log.info("Skipping duplicate inventory eventId={} eventType={}", eventId, eventType);
            return;
        }

        boolean restored = false;
        if (StringUtils.hasText(reservationKey)) {
            Optional<StockReservation> byKey = stockReservationRepository.findByReservationKeyForUpdate(reservationKey.trim());
            if (byKey.isPresent()) {
                releaseReservation(byKey.get());
                restored = true;
            }
        }
        if (!restored && orderId != null) {
            List<StockReservation> byOrder = stockReservationRepository.findAllByOrderIdForUpdate(orderId);
            if (!byOrder.isEmpty()) {
                for (StockReservation reservation : byOrder) {
                    releaseReservation(reservation);
                }
                restored = true;
            }
        }
        if (!restored && fallbackItems != null && !fallbackItems.isEmpty()) {
            restoreFallbackItems(fallbackItems);
        }

        processedEventRepository.save(new ProcessedEvent(eventId, eventType));
    }

    private ReservationResponse releaseReservation(StockReservation reservation) {
        if (reservation.getStatus() == ReservationStatus.RELEASED) {
            return ReservationResponse.from(reservation);
        }

        Map<UUID, Integer> toRestore = new TreeMap<>(CANONICAL_UUID_ORDER);
        for (StockReservationItem item : reservation.getItems()) {
            toRestore.merge(item.getProductId(), item.getQuantity(), Integer::sum);
        }

        if (!toRestore.isEmpty()) {
            List<StockItem> lockedItems = stockItemRepository.findAllByProductIdInForUpdate(toRestore.keySet());
            Map<UUID, StockItem> byProduct = lockedItems.stream()
                    .collect(Collectors.toMap(StockItem::getProductId, Function.identity()));
            for (Map.Entry<UUID, Integer> entry : toRestore.entrySet()) {
                StockItem stockItem = byProduct.get(entry.getKey());
                if (stockItem == null) {
                    throw new IllegalStateException("Missing stock item for reservation product " + entry.getKey());
                }
                stockItem.release(entry.getValue());
            }
            stockItemRepository.saveAll(lockedItems);
        }

        reservation.markReleased();
        return ReservationResponse.from(stockReservationRepository.save(reservation));
    }

    private void restoreFallbackItems(List<ReserveItemRequest> fallbackItems) {
        Map<UUID, Integer> toRestore = aggregateInAscendingOrder(fallbackItems);
        List<StockItem> lockedItems = stockItemRepository.findAllByProductIdInForUpdate(toRestore.keySet());
        Map<UUID, StockItem> byProduct = lockedItems.stream()
                .collect(Collectors.toMap(StockItem::getProductId, Function.identity()));

        List<StockItem> toSave = new ArrayList<>(toRestore.size());
        for (Map.Entry<UUID, Integer> entry : toRestore.entrySet()) {
            StockItem stockItem = byProduct.get(entry.getKey());
            if (stockItem == null) {
                stockItem = new StockItem(entry.getKey(), entry.getValue());
            } else {
                stockItem.release(entry.getValue());
            }
            toSave.add(stockItem);
        }
        stockItemRepository.saveAll(toSave);
    }

    private static ReservationResponse existingReservationResponse(StockReservation existing) {
        if (existing.getStatus() == ReservationStatus.RELEASED) {
            throw new ConflictException(
                    "RESERVATION_ALREADY_RELEASED",
                    "Reservation key was already released: " + existing.getReservationKey()
            );
        }
        return ReservationResponse.from(existing);
    }

    private static Map<UUID, Integer> aggregateInAscendingOrder(List<ReserveItemRequest> items) {
        Map<UUID, Integer> sorted = new TreeMap<>(CANONICAL_UUID_ORDER);
        for (ReserveItemRequest item : items) {
            if (item.quantity() <= 0) {
                throw new UnprocessableEntityException("INVALID_QUANTITY", "Quantity must be greater than 0");
            }
            sorted.merge(item.productId(), item.quantity(), Math::addExact);
        }
        return sorted;
    }
}
