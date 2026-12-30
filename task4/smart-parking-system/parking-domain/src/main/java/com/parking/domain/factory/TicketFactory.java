package com.parking.domain.factory;


import com.parking.domain.enums.TicketStatus;
import com.parking.domain.model.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;
public class TicketFactory {
    public ParkingTicket create(String ticketNumber, Vehicle vehicle, ParkingSlot slot,
                                LocalDateTime entryTime, BigDecimal hourlyRate) {
        return new ParkingTicket(null, ticketNumber, vehicle.getId(), vehicle.getRegistrationNumber(),
            vehicle.getVehicleType(), slot.getId(), slot.getFloorId(), slot.getFloorNumber(), slot.getSlotNumber(),
            entryTime, null, hourlyRate, null, TicketStatus.ACTIVE);
    }
    public static String formatTicketNumber(int year, long sequence) {
        return String.format("PKG-%d-%06d", year, sequence);
    }
}
