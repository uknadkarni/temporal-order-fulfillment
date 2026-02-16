-- V1__init_schema.sql
-- Database schema for Order Fulfillment System

-- Create inventory_items table
CREATE TABLE IF NOT EXISTS inventory_items (
    id BIGSERIAL PRIMARY KEY,
    sku VARCHAR(50) NOT NULL UNIQUE,
    product_name VARCHAR(255) NOT NULL,
    quantity INTEGER NOT NULL DEFAULT 0,
    reserved_quantity INTEGER NOT NULL DEFAULT 0,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_sku ON inventory_items(sku);

-- Create inventory_reservations table
CREATE TABLE IF NOT EXISTS inventory_reservations (
    id BIGSERIAL PRIMARY KEY,
    reservation_id VARCHAR(100) NOT NULL UNIQUE,
    idempotency_key VARCHAR(100) NOT NULL UNIQUE,
    order_id VARCHAR(100) NOT NULL,
    status VARCHAR(20) NOT NULL,
    reserved_items JSONB NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    released_at TIMESTAMP
);

CREATE INDEX idx_reservation_id ON inventory_reservations(reservation_id);
CREATE INDEX idx_idempotency_key ON inventory_reservations(idempotency_key);
CREATE INDEX idx_order_id ON inventory_reservations(order_id);

-- Create payment_records table
CREATE TABLE IF NOT EXISTS payment_records (
    id BIGSERIAL PRIMARY KEY,
    idempotency_key VARCHAR(100) NOT NULL UNIQUE,
    order_id VARCHAR(100) NOT NULL,
    payment_id VARCHAR(100) NOT NULL UNIQUE,
    amount DECIMAL(10, 2) NOT NULL,
    status VARCHAR(20) NOT NULL,
    gateway_transaction_id VARCHAR(100),
    refund_id VARCHAR(100),
    processed_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    refunded_at TIMESTAMP
);

CREATE INDEX idx_payment_id ON payment_records(payment_id);
CREATE INDEX idx_idempotency_key_payment ON payment_records(idempotency_key);
CREATE INDEX idx_order_id_payment ON payment_records(order_id);

-- Create shipment_records table
CREATE TABLE IF NOT EXISTS shipment_records (
    id BIGSERIAL PRIMARY KEY,
    idempotency_key VARCHAR(100) NOT NULL UNIQUE,
    order_id VARCHAR(100) NOT NULL,
    tracking_number VARCHAR(100) NOT NULL UNIQUE,
    carrier VARCHAR(50) NOT NULL,
    estimated_delivery_date TIMESTAMP,
    shipping_label VARCHAR(500),
    status VARCHAR(20) NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    cancelled_at TIMESTAMP
);

CREATE INDEX idx_tracking_number ON shipment_records(tracking_number);
CREATE INDEX idx_idempotency_key_shipment ON shipment_records(idempotency_key);
CREATE INDEX idx_order_id_shipment ON shipment_records(order_id);

-- Insert sample inventory data
INSERT INTO inventory_items (sku, product_name, quantity, reserved_quantity)
VALUES 
    ('LAPTOP-001', 'Dell XPS 15 Laptop', 50, 0),
    ('PHONE-001', 'iPhone 15 Pro', 100, 0),
    ('TABLET-001', 'iPad Pro 12.9', 75, 0),
    ('HEADPHONES-001', 'Sony WH-1000XM5', 200, 0),
    ('KEYBOARD-001', 'Logitech MX Keys', 150, 0),
    ('MOUSE-001', 'Logitech MX Master 3S', 180, 0),
    ('MONITOR-001', 'LG 27" 4K Monitor', 80, 0),
    ('WEBCAM-001', 'Logitech Brio 4K', 120, 0),
    ('SPEAKER-001', 'Sonos One Speaker', 90, 0),
    ('ROUTER-001', 'TP-Link WiFi 6 Router', 60, 0)
ON CONFLICT (sku) DO NOTHING;

-- Create function to update updated_at timestamp
CREATE OR REPLACE FUNCTION update_updated_at_column()
RETURNS TRIGGER AS $$
BEGIN
    NEW.updated_at = CURRENT_TIMESTAMP;
    RETURN NEW;
END;
$$ language 'plpgsql';

-- Create trigger to automatically update updated_at
CREATE TRIGGER update_inventory_items_updated_at 
    BEFORE UPDATE ON inventory_items
    FOR EACH ROW
    EXECUTE FUNCTION update_updated_at_column();

-- Add comments for documentation
COMMENT ON TABLE inventory_items IS 'Stores inventory information for products';
COMMENT ON TABLE inventory_reservations IS 'Tracks inventory reservations for orders with idempotency support';
COMMENT ON TABLE payment_records IS 'Records all payment transactions with idempotency support';
COMMENT ON TABLE shipment_records IS 'Tracks shipment information for orders';

COMMENT ON COLUMN inventory_items.reserved_quantity IS 'Quantity reserved for in-progress orders';
COMMENT ON COLUMN inventory_reservations.reserved_items IS 'JSONB array of reserved items with SKU and quantity';
COMMENT ON COLUMN payment_records.idempotency_key IS 'Unique key for idempotent payment processing';
COMMENT ON COLUMN shipment_records.idempotency_key IS 'Unique key for idempotent shipment creation';
