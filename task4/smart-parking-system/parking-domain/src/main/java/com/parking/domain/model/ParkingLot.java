package com.parking.domain.model;


import java.util.List;
import java.util.UUID;
public class ParkingLot {
    private final UUID id; private final String name; private final String address; private final List<ParkingFloor> floors;
    public ParkingLot(UUID id, String name, String address, List<ParkingFloor> floors) {
        this.id = id == null ? UUID.randomUUID() : id; this.name = name; this.address = address; this.floors = List.copyOf(floors);
    }
    public int getTotalCapacity() { return floors.stream().mapToInt(ParkingFloor::getTotalSlots).sum(); }
    public UUID getId(){return id;} public String getName(){return name;} public String getAddress(){return address;}
    public List<ParkingFloor> getFloors(){return floors;}
}
