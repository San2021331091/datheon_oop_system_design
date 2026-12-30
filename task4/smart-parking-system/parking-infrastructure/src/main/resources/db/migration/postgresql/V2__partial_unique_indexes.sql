CREATE UNIQUE INDEX uq_one_active_ticket_per_vehicle
    ON parking_ticket(vehicle_id) WHERE status = 'ACTIVE';
CREATE UNIQUE INDEX uq_one_active_ticket_per_slot
    ON parking_ticket(slot_id) WHERE status = 'ACTIVE';
