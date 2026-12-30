-- H2 has no partial indexes; the unique active_vehicle_id / active_slot_id columns
-- in V1 provide the same one-active-ticket guarantee.
CREATE INDEX idx_ticket_active_vehicle ON parking_ticket(active_vehicle_id);
CREATE INDEX idx_ticket_active_slot ON parking_ticket(active_slot_id);
