package com.ecommerce.inventory.dto;

import com.ecommerce.inventory.domain.ReservationStatus;
import com.ecommerce.inventory.domain.StockReservation;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Reservation state returned by reserve and release endpoints.
 */
public record ReservationResponse(
        UUID reservationId,
        String reservationKey,
        UUID orderId,
        ReservationStatus status,
        List<ReservationItemResponse> items,
        Instant createdAt,
        Instant releasedAt
) {
    public static ReservationResponse from(StockReservation reservation) {
        List<ReservationItemResponse> itemResponses = reservation.getItems().stream()
                .map(i -> new ReservationItemResponse(i.getProductId(), i.getQuantity()))
                .toList();
        return new ReservationResponse(
                reservation.getId(),
                reservation.getReservationKey(),
                reservation.getOrderId(),
                reservation.getStatus(),
                itemResponses,
                reservation.getCreatedAt(),
                reservation.getReleasedAt()
        );
    }
}
