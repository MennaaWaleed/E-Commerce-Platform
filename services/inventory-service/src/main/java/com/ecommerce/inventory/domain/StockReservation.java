package com.ecommerce.inventory.domain;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Idempotent reservation record preventing double deductions and enabling compensating release.
 */
@Entity
@Table(name = "stock_reservations")
public class StockReservation {

    @Id
    @Column(name = "id", nullable = false)
    private UUID id;

    @Column(name = "reservation_key", nullable = false, unique = true, length = 128)
    private String reservationKey;

    @Column(name = "order_id")
    private UUID orderId;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private ReservationStatus status;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "released_at")
    private Instant releasedAt;

    @OneToMany(mappedBy = "reservation", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<StockReservationItem> items = new ArrayList<>();

    protected StockReservation() {
    }

    public StockReservation(UUID id, String reservationKey, UUID orderId) {
        this.id = id;
        this.reservationKey = reservationKey;
        this.orderId = orderId;
        this.status = ReservationStatus.DEDUCTED;
    }

    @PrePersist
    void onCreate() {
        if (this.id == null) {
            this.id = UUID.randomUUID();
        }
        if (this.createdAt == null) {
            this.createdAt = Instant.now();
        }
    }

    public void addItem(UUID productId, int quantity) {
        this.items.add(new StockReservationItem(UUID.randomUUID(), this, productId, quantity));
    }

    public void markReleased() {
        this.status = ReservationStatus.RELEASED;
        this.releasedAt = Instant.now();
    }

    public UUID getId() {
        return id;
    }

    public String getReservationKey() {
        return reservationKey;
    }

    public UUID getOrderId() {
        return orderId;
    }

    public ReservationStatus getStatus() {
        return status;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getReleasedAt() {
        return releasedAt;
    }

    public List<StockReservationItem> getItems() {
        return items;
    }
}
