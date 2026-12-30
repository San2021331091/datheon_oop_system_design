package com.parking.infrastructure.entity;


import com.parking.domain.enums.*;
import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;
public final class Entities {
    private Entities() {}

    @Entity(name="ParkingLotEntity") @Table(name="parking_lot")
    public static class ParkingLotEntity {
        @Id public UUID id; public String name; public String address;
        @Column(name="created_at") public LocalDateTime createdAt;
    }
    @Entity(name="ParkingFloorEntity") @Table(name="parking_floor",
        uniqueConstraints=@UniqueConstraint(columnNames={"parking_lot_id","floor_number"}))
    public static class ParkingFloorEntity {
        @Id public UUID id;
        @Column(name="parking_lot_id", nullable=false) public UUID parkingLotId;
        @Column(name="floor_number", nullable=false) public int floorNumber;
    }
    @Entity(name="ParkingSlotEntity") @Table(name="parking_slot",
        uniqueConstraints=@UniqueConstraint(columnNames={"floor_id","slot_number"}))
    public static class ParkingSlotEntity {
        @Id public UUID id;
        @Column(name="floor_id", nullable=false) public UUID floorId;
        @Column(name="slot_number", nullable=false, length=16) public String slotNumber;
        @Enumerated(EnumType.STRING) @Column(name="slot_type", nullable=false, length=24) public SlotType slotType;
        @Enumerated(EnumType.STRING) @Column(nullable=false, length=24) public SlotStatus status;
        @Column(name="charging_enabled", nullable=false) public boolean chargingEnabled;
        @Version public long version;
    }
    @Entity(name="VehicleEntity") @Table(name="vehicle")
    public static class VehicleEntity {
        @Id public UUID id;
        @Column(name="registration_number", nullable=false, unique=true, length=32) public String registrationNumber;
        @Enumerated(EnumType.STRING) @Column(name="vehicle_type", nullable=false, length=24) public VehicleType vehicleType;
        @Column(name="owner_name", length=100) public String ownerName;
        @Column(name="created_at", nullable=false) public LocalDateTime createdAt;
    }
    @Entity(name="ParkingTicketEntity") @Table(name="parking_ticket")
    public static class ParkingTicketEntity {
        @Id public UUID id;
        @Column(name="ticket_number", nullable=false, unique=true, length=24) public String ticketNumber;
        @Column(name="vehicle_id", nullable=false) public UUID vehicleId;
        @Column(name="slot_id", nullable=false) public UUID slotId;
        @Column(name="entry_time", nullable=false) public LocalDateTime entryTime;
        @Column(name="exit_time") public LocalDateTime exitTime;
        @Column(name="hourly_rate", nullable=false, precision=19, scale=2) public BigDecimal hourlyRate;
        @Column(name="total_amount", precision=19, scale=2) public BigDecimal totalAmount;
        @Enumerated(EnumType.STRING) @Column(nullable=false, length=24) public TicketStatus status;
        @Column(name="active_vehicle_id", unique=true) public UUID activeVehicleId;
        @Column(name="active_slot_id", unique=true) public UUID activeSlotId;
        @Version public long version;
    }
    @Entity(name="PaymentEntity") @Table(name="payment")
    public static class PaymentEntity {
        @Id public UUID id;
        @Column(name="ticket_id", nullable=false) public UUID ticketId;
        @Column(nullable=false, precision=19, scale=2) public BigDecimal amount;
        @Enumerated(EnumType.STRING) @Column(name="payment_method", nullable=false, length=24) public PaymentMethod paymentMethod;
        @Enumerated(EnumType.STRING) @Column(name="payment_status", nullable=false, length=24) public PaymentStatus paymentStatus;
        @Column(name="payment_time", nullable=false) public LocalDateTime paymentTime;
        @Column(name="idempotency_key", unique=true, length=80) public String idempotencyKey;
    }
    @Entity(name="PricingRuleEntity") @Table(name="pricing_rule")
    public static class PricingRuleEntity {
        @Id public UUID id;
        @Enumerated(EnumType.STRING) @Column(name="vehicle_type", nullable=false, unique=true, length=24) public VehicleType vehicleType;
        @Column(name="hourly_rate", nullable=false, precision=19, scale=2) public BigDecimal hourlyRate;
        @Column(name="peak_multiplier", nullable=false, precision=9, scale=4) public BigDecimal peakMultiplier;
        @Column(name="weekend_multiplier", nullable=false, precision=9, scale=4) public BigDecimal weekendMultiplier;
        @Column(nullable=false) public boolean active;
    }
    @Entity(name="AppSettingEntity") @Table(name="app_setting")
    public static class AppSettingEntity {
        @Id @Column(name="setting_key", length=80) public String key;
        @Column(name="setting_value", length=500) public String value;
    }
    @Entity(name="TicketCounterEntity") @Table(name="ticket_counter")
    public static class TicketCounterEntity {
        @Id public int id;
        @Column(name="current_value", nullable=false) public long currentValue;
    }
}
