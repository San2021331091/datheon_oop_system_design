CREATE TABLE parking_lot (
    id UUID PRIMARY KEY,
    name VARCHAR(150) NOT NULL,
    address VARCHAR(300),
    created_at TIMESTAMP
);
CREATE TABLE parking_floor (
    id UUID PRIMARY KEY,
    parking_lot_id UUID NOT NULL REFERENCES parking_lot(id),
    floor_number INTEGER NOT NULL,
    CONSTRAINT uq_floor_number UNIQUE (parking_lot_id, floor_number)
);
CREATE TABLE parking_slot (
    id UUID PRIMARY KEY,
    floor_id UUID NOT NULL REFERENCES parking_floor(id),
    slot_number VARCHAR(16) NOT NULL,
    slot_type VARCHAR(24) NOT NULL,
    status VARCHAR(24) NOT NULL,
    charging_enabled BOOLEAN NOT NULL DEFAULT FALSE,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT uq_slot_number UNIQUE (floor_id, slot_number)
);
CREATE TABLE vehicle (
    id UUID PRIMARY KEY,
    registration_number VARCHAR(32) NOT NULL UNIQUE,
    vehicle_type VARCHAR(24) NOT NULL,
    owner_name VARCHAR(100),
    created_at TIMESTAMP NOT NULL
);
CREATE TABLE parking_ticket (
    id UUID PRIMARY KEY,
    ticket_number VARCHAR(24) NOT NULL UNIQUE,
    vehicle_id UUID NOT NULL REFERENCES vehicle(id),
    slot_id UUID NOT NULL REFERENCES parking_slot(id),
    entry_time TIMESTAMP NOT NULL,
    exit_time TIMESTAMP,
    hourly_rate DECIMAL(19,2) NOT NULL,
    total_amount DECIMAL(19,2),
    status VARCHAR(24) NOT NULL,
    active_vehicle_id UUID UNIQUE,
    active_slot_id UUID UNIQUE,
    version BIGINT NOT NULL DEFAULT 0
);
CREATE TABLE payment (
    id UUID PRIMARY KEY,
    ticket_id UUID NOT NULL REFERENCES parking_ticket(id),
    amount DECIMAL(19,2) NOT NULL,
    payment_method VARCHAR(24) NOT NULL,
    payment_status VARCHAR(24) NOT NULL,
    payment_time TIMESTAMP NOT NULL,
    idempotency_key VARCHAR(80) UNIQUE
);
CREATE TABLE pricing_rule (
    id UUID PRIMARY KEY,
    vehicle_type VARCHAR(24) NOT NULL UNIQUE,
    hourly_rate DECIMAL(19,2) NOT NULL,
    peak_multiplier DECIMAL(9,4) NOT NULL,
    weekend_multiplier DECIMAL(9,4) NOT NULL,
    active BOOLEAN NOT NULL DEFAULT TRUE
);
CREATE TABLE app_setting (
    setting_key VARCHAR(80) PRIMARY KEY,
    setting_value VARCHAR(500)
);
CREATE TABLE ticket_counter (
    id INTEGER PRIMARY KEY,
    current_value BIGINT NOT NULL
);
CREATE INDEX idx_slot_floor_status ON parking_slot(floor_id, status);
CREATE INDEX idx_ticket_status ON parking_ticket(status);
CREATE INDEX idx_ticket_entry_time ON parking_ticket(entry_time);
CREATE INDEX idx_payment_time ON payment(payment_time);
