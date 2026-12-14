package com.ecommerce.inventory.service;

import com.ecommerce.inventory.domain.ProcessedEvent;
import com.ecommerce.inventory.domain.ReservationStatus;
import com.ecommerce.inventory.domain.StockItem;
import com.ecommerce.inventory.domain.StockReservation;
import com.ecommerce.inventory.dto.InventoryAvailabilityItem;
import com.ecommerce.inventory.dto.ReleaseInventoryRequest;
import com.ecommerce.inventory.dto.ReservationResponse;
import com.ecommerce.inventory.dto.ReserveInventoryRequest;
import com.ecommerce.inventory.dto.ReserveItemRequest;
import com.ecommerce.inventory.exception.ConflictException;
import com.ecommerce.inventory.repository.ProcessedEventRepository;
import com.ecommerce.inventory.repository.StockItemRepository;
import com.ecommerce.inventory.repository.StockReservationRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class InventoryServiceTest {

    @Mock
    private StockItemRepository stockItemRepository;

    @Mock
    private StockReservationRepository stockReservationRepository;

    @Mock
    private ProcessedEventRepository processedEventRepository;

    private InventoryService inventoryService;

    @BeforeEach
    void setUp() {
        inventoryService = new InventoryService(stockItemRepository, stockReservationRepository, processedEventRepository);
    }

    @Test
    void getAvailabilityDefaultsMissingStockToZeroAndDeduplicatesIds() {
        UUID p1 = UUID.randomUUID();
        UUID p2 = UUID.randomUUID();
        when(stockItemRepository.findAllByProductIdIn(any())).thenReturn(List.of(new StockItem(p1, 7)));

        List<InventoryAvailabilityItem> result = inventoryService.getAvailability(List.of(p1, p2, p1));

        assertThat(result).hasSize(2);
        assertThat(result.get(0)).isEqualTo(new InventoryAvailabilityItem(p1, 7, true));
        assertThat(result.get(1)).isEqualTo(new InventoryAvailabilityItem(p2, 0, false));
    }

    @Test
    void reserveLocksInAscendingProductOrderAndDeductsStock() {
        UUID higherId = UUID.fromString("ffffffff-0000-0000-0000-000000000002");
        UUID lowerId = UUID.fromString("00000000-0000-0000-0000-000000000001");
        UUID orderId = UUID.randomUUID();
        StockItem lowStock = new StockItem(lowerId, 5);
        StockItem highStock = new StockItem(higherId, 3);

        when(stockReservationRepository.findByReservationKey("res-1")).thenReturn(Optional.empty());
        when(stockItemRepository.findAllByProductIdInForUpdate(any())).thenReturn(List.of(lowStock, highStock));
        when(stockReservationRepository.save(any(StockReservation.class))).thenAnswer(inv -> inv.getArgument(0));

        ReservationResponse response = inventoryService.reserve(new ReserveInventoryRequest(
                "res-1",
                orderId,
                List.of(
                        new ReserveItemRequest(higherId, 2),
                        new ReserveItemRequest(lowerId, 1),
                        new ReserveItemRequest(lowerId, 2)
                )
        ));

        @SuppressWarnings("unchecked")
        ArgumentCaptor<Collection<UUID>> lockOrderCaptor = ArgumentCaptor.forClass(Collection.class);
        verify(stockItemRepository).findAllByProductIdInForUpdate(lockOrderCaptor.capture());
        assertThat(lockOrderCaptor.getValue()).containsExactly(lowerId, higherId);

        assertThat(lowStock.getAvailableQty()).isEqualTo(2);
        assertThat(highStock.getAvailableQty()).isEqualTo(1);
        assertThat(response.status()).isEqualTo(ReservationStatus.DEDUCTED);
        assertThat(response.items()).hasSize(2);
    }

    @Test
    void reserveIsIdempotentWhenReservationKeyAlreadyDeducted() {
        UUID productId = UUID.randomUUID();
        StockReservation existing = new StockReservation(UUID.randomUUID(), "res-dup", UUID.randomUUID());
        existing.addItem(productId, 2);
        when(stockReservationRepository.findByReservationKey("res-dup")).thenReturn(Optional.of(existing));

        ReservationResponse response = inventoryService.reserve(new ReserveInventoryRequest(
                "res-dup", existing.getOrderId(), List.of(new ReserveItemRequest(productId, 2))
        ));

        assertThat(response.reservationId()).isEqualTo(existing.getId());
        assertThat(response.status()).isEqualTo(ReservationStatus.DEDUCTED);
        verify(stockItemRepository, never()).findAllByProductIdInForUpdate(any());
    }

    @Test
    void reserveThrows409WhenStockInsufficient() {
        UUID productId = UUID.randomUUID();
        StockItem item = new StockItem(productId, 1);
        when(stockReservationRepository.findByReservationKey("res-oos")).thenReturn(Optional.empty());
        when(stockItemRepository.findAllByProductIdInForUpdate(any())).thenReturn(List.of(item));

        assertThatThrownBy(() -> inventoryService.reserve(new ReserveInventoryRequest(
                "res-oos", UUID.randomUUID(), List.of(new ReserveItemRequest(productId, 2))
        ))).isInstanceOf(ConflictException.class);

        assertThat(item.getAvailableQty()).isEqualTo(1);
        verify(stockReservationRepository, never()).save(any());
    }

    @Test
    void releaseRestoresStockAndIsIdempotent() {
        UUID productId = UUID.randomUUID();
        StockItem item = new StockItem(productId, 3);
        StockReservation reservation = new StockReservation(UUID.randomUUID(), "res-rel", UUID.randomUUID());
        reservation.addItem(productId, 2);

        when(stockReservationRepository.findByReservationKeyForUpdate("res-rel")).thenReturn(Optional.of(reservation));
        when(stockItemRepository.findAllByProductIdInForUpdate(any())).thenReturn(List.of(item));
        when(stockReservationRepository.save(any(StockReservation.class))).thenAnswer(inv -> inv.getArgument(0));

        ReservationResponse released = inventoryService.release(new ReleaseInventoryRequest("res-rel", null));
        assertThat(released.status()).isEqualTo(ReservationStatus.RELEASED);
        assertThat(item.getAvailableQty()).isEqualTo(5);

        ReservationResponse replay = inventoryService.release(new ReleaseInventoryRequest("res-rel", null));
        assertThat(replay.status()).isEqualTo(ReservationStatus.RELEASED);
        assertThat(item.getAvailableQty()).isEqualTo(5);
    }

    @Test
    void restoreFromEventSkipsDuplicateEventIdAndRestoresNewEvent() {
        UUID duplicateEventId = UUID.randomUUID();
        when(processedEventRepository.existsById(duplicateEventId)).thenReturn(true);

        inventoryService.restoreFromEvent(duplicateEventId, "order.cancelled", "res-1", null, List.of());
        verify(stockReservationRepository, never()).findByReservationKeyForUpdate(any());

        UUID newEventId = UUID.randomUUID();
        UUID productId = UUID.randomUUID();
        StockItem stockItem = new StockItem(productId, 4);
        StockReservation reservation = new StockReservation(UUID.randomUUID(), "res-cancel", UUID.randomUUID());
        reservation.addItem(productId, 3);

        when(processedEventRepository.existsById(newEventId)).thenReturn(false);
        when(stockReservationRepository.findByReservationKeyForUpdate("res-cancel")).thenReturn(Optional.of(reservation));
        when(stockItemRepository.findAllByProductIdInForUpdate(any())).thenReturn(List.of(stockItem));
        when(stockReservationRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        inventoryService.restoreFromEvent(newEventId, "order.cancelled", "res-cancel", reservation.getOrderId(), List.of());

        assertThat(stockItem.getAvailableQty()).isEqualTo(7);
        verify(processedEventRepository).save(any(ProcessedEvent.class));
    }
}
