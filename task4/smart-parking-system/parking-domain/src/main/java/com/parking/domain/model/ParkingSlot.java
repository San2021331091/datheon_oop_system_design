package com.parking.domain.model;


import com.parking.domain.enums.SlotStatus;
import com.parking.domain.enums.SlotType;
import com.parking.domain.exception.InvalidParkingSlotException;
import java.util.UUID;
public class ParkingSlot {
    private final UUID id; private final UUID floorId; private final int floorNumber;
    private final String slotNumber; private final SlotType slotType;
    private SlotStatus status; private final boolean chargingEnabled; private final long version;
    public ParkingSlot(UUID id, UUID floorId, int floorNumber, String slotNumber, SlotType slotType,
                       SlotStatus status, boolean chargingEnabled, long version) {
        this.id = id == null ? UUID.randomUUID() : id; this.floorId = floorId; this.floorNumber = floorNumber;
        this.slotNumber = slotNumber; this.slotType = slotType; this.status = status;
        this.chargingEnabled = chargingEnabled; this.version = version;
    }
    public boolean isAvailable() { return status == SlotStatus.AVAILABLE; }
    public void occupy() {
        if (!isAvailable()) throw new InvalidParkingSlotException("Parking slot " + slotNumber + " is not available.");
        status = SlotStatus.OCCUPIED;
    }
    public void release() {
        if (status != SlotStatus.OCCUPIED && status != SlotStatus.RESERVED)
            throw new InvalidParkingSlotException("Parking slot " + slotNumber + " is not occupied.");
        status = SlotStatus.AVAILABLE;
    }
    public void setOutOfService(boolean out) {
        if (out && status == SlotStatus.OCCUPIED)
            throw new InvalidParkingSlotException("An occupied slot cannot be taken out of service.");
        status = out ? SlotStatus.OUT_OF_SERVICE : SlotStatus.AVAILABLE;
    }
    public UUID getId(){return id;} public UUID getFloorId(){return floorId;} public int getFloorNumber(){return floorNumber;}
    public String getSlotNumber(){return slotNumber;} public SlotType getSlotType(){return slotType;}
    public SlotStatus getStatus(){return status;} public boolean isChargingEnabled(){return chargingEnabled;}
    public long getVersion(){return version;}
}
