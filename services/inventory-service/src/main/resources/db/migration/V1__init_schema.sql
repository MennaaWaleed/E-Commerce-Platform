CREATE TABLE stock_items (
    product_id UUID PRIMARY KEY,
    available_qty INTEGER NOT NULL,
    version BIGINT NOT NULL DEFAULT 0,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT chk_stock_items_available_qty CHECK (available_qty >= 0)
);

CREATE TABLE stock_reservations (
    id UUID PRIMARY KEY,
    reservation_key VARCHAR(128) NOT NULL,
    order_id UUID NULL,
    status VARCHAR(20) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    released_at TIMESTAMPTZ NULL,
    CONSTRAINT uq_stock_reservations_key UNIQUE (reservation_key),
    CONSTRAINT chk_stock_reservations_status CHECK (status IN ('DEDUCTED', 'RELEASED'))
);

CREATE INDEX idx_stock_reservations_order_id ON stock_reservations (order_id);

CREATE TABLE stock_reservation_items (
    id UUID PRIMARY KEY,
    reservation_id UUID NOT NULL,
    product_id UUID NOT NULL,
    quantity INTEGER NOT NULL,
    CONSTRAINT fk_stock_reservation_items_reservation
        FOREIGN KEY (reservation_id) REFERENCES stock_reservations (id) ON DELETE CASCADE,
    CONSTRAINT fk_stock_reservation_items_product
        FOREIGN KEY (product_id) REFERENCES stock_items (product_id) ON DELETE RESTRICT,
    CONSTRAINT uq_stock_reservation_items_res_prod UNIQUE (reservation_id, product_id),
    CONSTRAINT chk_stock_reservation_items_qty CHECK (quantity > 0)
);

CREATE TABLE processed_events (
    event_id UUID PRIMARY KEY,
    event_type VARCHAR(100) NOT NULL,
    processed_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);
