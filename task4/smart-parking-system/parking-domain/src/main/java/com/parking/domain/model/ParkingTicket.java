package com.parking.domain.model;


import com.parking.domain.enums.TicketStatus;
import com.parking.domain.enums.VehicleType;
import com.parking.domain.exception.TicketAlreadyCompletedException;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.UUID;
public class ParkingTicket {
    private final UUID id; private final String ticketNumber; private final UUID vehicleId;
    private final String registrationNumber; private final VehicleType vehicleType;
    private final UUID parkingSlotId; private final UUID floorId; private final int floorNumber; private final String slotNumber;
    private final LocalDateTime entryTime; private LocalDateTime exitTime;
    private final BigDecimal hourlyRate; private BigDecimal totalAmount; private TicketStatus status;
    public ParkingTicket(UUID id, String ticketNumber, UUID vehicleId, String registrationNumber, VehicleType vehicleType,
                         UUID parkingSlotId, UUID floorId, int floorNumber, String slotNumber, LocalDateTime entryTime,
                         LocalDateTime exitTime, BigDecimal hourlyRate, BigDecimal totalAmount, TicketStatus status) {
        this.id = id == null ? UUID.randomUUID() : id; this.ticketNumber = ticketNumber; this.vehicleId = vehicleId;
        this.registrationNumber = registrationNumber; this.vehicleType = vehicleType; this.parkingSlotId = parkingSlotId;
        this.floorId = floorId; this.floorNumber = floorNumber; this.slotNumber = slotNumber; this.entryTime = entryTime;
        this.exitTime = exitTime; this.hourlyRate = hourlyRate; this.totalAmount = totalAmount; this.status = status;
    }
    public boolean isActive() { return status == TicketStatus.ACTIVE; }
    public void complete(LocalDateTime exit, BigDecimal amount) {
        if (!isActive()) throw new TicketAlreadyCompletedException("Ticket " + ticketNumber + " is already " + status + ".");
        this.exitTime = exit; this.totalAmount = amount; this.status = TicketStatus.COMPLETED;
    }
    public void cancel() {
        if (!isActive()) throw new TicketAlreadyCompletedException("Only an active ticket can be cancelled.");
        this.status = TicketStatus.CANCELLED;
    }
    public long durationMinutes(LocalDateTime until) {
        LocalDateTime end = exitTime != null ? exitTime : until;
        return Math.max(0, Duration.between(entryTime, end).toMinutes());
    }
    public UUID getId(){return id;} public String getTicketNumber(){return ticketNumber;} public UUID getVehicleId(){return vehicleId;}
    public String getRegistrationNumber(){return registrationNumber;} public VehicleType getVehicleType(){return vehicleType;}
    public UUID getParkingSlotId(){return parkingSlotId;} public UUID getFloorId(){return floorId;}
    public int getFloorNumber(){return floorNumber;} public String getSlotNumber(){return slotNumber;}
    public LocalDateTime getEntryTime(){return entryTime;} public LocalDateTime getExitTime(){return exitTime;}
    public BigDecimal getHourlyRate(){return hourlyRate;} public BigDecimal getTotalAmount(){return totalAmount;}
    public TicketStatus getStatus(){return status;}
}
