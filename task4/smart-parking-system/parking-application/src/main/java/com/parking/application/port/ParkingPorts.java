package com.parking.application.port;


import com.parking.domain.enums.*;
import com.parking.domain.model.*;
import com.parking.domain.strategy.PricingPolicy;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Persistence ports (dependency inversion): application depends on these, infrastructure implements them. */
public final class ParkingPorts {
    private ParkingPorts() {}

    public interface VehiclePort {
        Optional<Vehicle> findByRegistration(String registrationNumber);
        Vehicle save(Vehicle vehicle);
    }
    public interface SlotPort {
        List<ParkingFloor> findAllFloors();
        Optional<ParkingSlot> findById(UUID id);
        /** Pessimistically locks the slot row inside the current transaction and returns fresh state. */
        Optional<ParkingSlot> lockById(UUID id);
        void updateStatus(UUID slotId, SlotStatus status);
    }
    public interface TicketPort {
        long nextTicketSequence();
        ParkingTicket save(ParkingTicket ticket);
        void update(ParkingTicket ticket);
        Optional<ParkingTicket> findByTicketNumber(String ticketNumber);
        Optional<ParkingTicket> findActiveByVehicleId(UUID vehicleId);
        Optional<ParkingTicket> findActiveByRegistration(String registrationNumber);
        List<ParkingTicket> findActive();
        List<ParkingTicket> history(String search, VehicleType type, TicketStatus status,
                                     LocalDate from, LocalDate to, int page, int size);
        long historyCount(String search, VehicleType type, TicketStatus status, LocalDate from, LocalDate to);
        List<ParkingTicket> findCompletedBetween(LocalDateTime from, LocalDateTime to);
        long countActive();
    }
    public interface PaymentPort {
        Payment save(Payment payment);
        Optional<Payment> findByIdempotencyKey(String key);
        Optional<Payment> findSuccessfulByTicketId(UUID ticketId);
        BigDecimal revenueBetween(LocalDateTime from, LocalDateTime to);
        List<Payment> successfulBetween(LocalDateTime from, LocalDateTime to);
    }
    public interface PricingPort {
        Optional<PricingPolicy> findByVehicleType(VehicleType type);
        List<PricingPolicy> findAll();
        PricingPolicy save(PricingPolicy policy);
    }
    public interface SettingsPort {
        String get(String key, String defaultValue);
        void put(String key, String value);
        Optional<ParkingLot> findLot();
        void updateLot(String name, String address);
    }
}
