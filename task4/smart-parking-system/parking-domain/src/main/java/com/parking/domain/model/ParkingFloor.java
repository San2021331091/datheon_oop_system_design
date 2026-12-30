package com.parking.domain.model;


import java.util.List;
import java.util.UUID;
public class ParkingFloor {
    private final UUID id; private final int floorNumber; private final List<ParkingSlot> slots;
    public ParkingFloor(UUID id, int floorNumber, List<ParkingSlot> slots) {
        this.id = id == null ? UUID.randomUUID() : id; this.floorNumber = floorNumber; this.slots = List.copyOf(slots);
    }
    public List<ParkingSlot> getAvailableSlots() { return slots.stream().filter(ParkingSlot::isAvailable).toList(); }
    public int getTotalSlots() { return slots.size(); }
    public double occupancyPercent() {
        if (slots.isEmpty()) return 0;
        long used = slots.stream().filter(s -> !s.isAvailable()).count();
        return used * 100.0 / slots.size();
    }
    public UUID getId(){return id;} public int getFloorNumber(){return floorNumber;} public List<ParkingSlot> getSlots(){return slots;}
}
