package com.parking.infrastructure.adapter;


import com.parking.application.port.ParkingPorts.*;
import com.parking.domain.enums.*;
import com.parking.domain.factory.VehicleFactory;
import com.parking.domain.model.*;
import com.parking.domain.strategy.PricingPolicy;
import com.parking.infrastructure.entity.Entities.*;
import com.parking.infrastructure.repository.*;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.springframework.stereotype.Component;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;
public final class PersistenceAdapters {
    private PersistenceAdapters() {}
    static final VehicleFactory VEHICLE_FACTORY = new VehicleFactory();

    @Component
    public static class VehicleAdapter implements VehiclePort {
        private final VehicleRepo repo;
        public VehicleAdapter(VehicleRepo repo) { this.repo = repo; }
        public Optional<Vehicle> findByRegistration(String reg) {
            return repo.findByRegistrationNumber(reg).map(e ->
                VEHICLE_FACTORY.createVehicle(e.id, e.vehicleType, e.registrationNumber, e.ownerName, e.createdAt));
        }
        public Vehicle save(Vehicle v) {
            VehicleEntity e = new VehicleEntity();
            e.id = v.getId(); e.registrationNumber = v.getRegistrationNumber(); e.vehicleType = v.getVehicleType();
            e.ownerName = v.getOwnerName(); e.createdAt = v.getCreatedAt();
            repo.saveAndFlush(e); return v;
        }
    }

    @Component
    public static class SlotAdapter implements SlotPort {
        private final FloorRepo floors; private final SlotRepo slots;
        @PersistenceContext private EntityManager entityManager;
        public SlotAdapter(FloorRepo floors, SlotRepo slots) { this.floors = floors; this.slots = slots; }
        private ParkingSlot toDomain(ParkingSlotEntity e, int floorNumber) {
            return new ParkingSlot(e.id, e.floorId, floorNumber, e.slotNumber, e.slotType, e.status, e.chargingEnabled, e.version);
        }
        public List<ParkingFloor> findAllFloors() {
            Map<UUID, List<ParkingSlotEntity>> byFloor = slots.findAllByOrderBySlotNumberAsc().stream()
                .collect(Collectors.groupingBy(s -> s.floorId));
            return floors.findAllByOrderByFloorNumberAsc().stream().map(f -> new ParkingFloor(f.id, f.floorNumber,
                byFloor.getOrDefault(f.id, List.of()).stream().map(s -> toDomain(s, f.floorNumber)).toList())).toList();
        }
        private int floorNumber(UUID floorId) {
            return floors.findById(floorId).map(f -> f.floorNumber).orElse(0);
        }
        public Optional<ParkingSlot> findById(UUID id) {
            return slots.findById(id).map(e -> toDomain(e, floorNumber(e.floorId)));
        }
        public Optional<ParkingSlot> lockById(UUID id) {
            // The slot entity may already be in this transaction's persistence context
            // (loaded by findAllFloors) with state from before a concurrent transaction
            // committed. Locking that stale managed entity fails the version check, so
            // detach it first and let the lock query load the current row state.
            slots.findById(id).ifPresent(entityManager::detach);
            return slots.lockById(id).map(e -> toDomain(e, floorNumber(e.floorId)));
        }
        public void updateStatus(UUID slotId, SlotStatus status) {
            slots.findById(slotId).ifPresent(e -> { e.status = status; slots.saveAndFlush(e); });
        }
    }

    @Component
    public static class TicketAdapter implements TicketPort {
        private final TicketRepo tickets; private final VehicleRepo vehicles; private final SlotRepo slots;
        private final FloorRepo floors; private final CounterRepo counter;
        public TicketAdapter(TicketRepo tickets, VehicleRepo vehicles, SlotRepo slots, FloorRepo floors, CounterRepo counter) {
            this.tickets = tickets; this.vehicles = vehicles; this.slots = slots; this.floors = floors; this.counter = counter;
        }
        public long nextTicketSequence() {
            TicketCounterEntity c = counter.lockById(1).orElseGet(() -> {
                TicketCounterEntity n = new TicketCounterEntity(); n.id = 1; n.currentValue = 0; return counter.saveAndFlush(n);
            });
            c.currentValue++; counter.saveAndFlush(c); return c.currentValue;
        }
        private ParkingTicketEntity toEntity(ParkingTicket t) {
            ParkingTicketEntity e = new ParkingTicketEntity();
            e.id = t.getId(); e.ticketNumber = t.getTicketNumber(); e.vehicleId = t.getVehicleId(); e.slotId = t.getParkingSlotId();
            e.entryTime = t.getEntryTime(); e.exitTime = t.getExitTime(); e.hourlyRate = t.getHourlyRate();
            e.totalAmount = t.getTotalAmount(); e.status = t.getStatus();
            e.activeVehicleId = t.isActive() ? t.getVehicleId() : null;
            e.activeSlotId = t.isActive() ? t.getParkingSlotId() : null;
            return e;
        }
        private ParkingTicket toDomain(ParkingTicketEntity e) {
            VehicleEntity v = vehicles.findById(e.vehicleId).orElseThrow();
            ParkingSlotEntity s = slots.findById(e.slotId).orElseThrow();
            int floorNumber = floors.findById(s.floorId).map(f -> f.floorNumber).orElse(0);
            return new ParkingTicket(e.id, e.ticketNumber, e.vehicleId, v.registrationNumber, v.vehicleType,
                e.slotId, s.floorId, floorNumber, s.slotNumber, e.entryTime, e.exitTime, e.hourlyRate, e.totalAmount, e.status);
        }
        public ParkingTicket save(ParkingTicket t) { tickets.saveAndFlush(toEntity(t)); return t; }
        public void update(ParkingTicket t) {
            tickets.findById(t.getId()).ifPresent(e -> {
                e.exitTime = t.getExitTime(); e.totalAmount = t.getTotalAmount(); e.status = t.getStatus();
                e.activeVehicleId = t.isActive() ? t.getVehicleId() : null;
                e.activeSlotId = t.isActive() ? t.getParkingSlotId() : null;
                tickets.saveAndFlush(e);
            });
        }
        public Optional<ParkingTicket> findByTicketNumber(String n) { return tickets.findByTicketNumber(n).map(this::toDomain); }
        public Optional<ParkingTicket> findActiveByVehicleId(UUID id) {
            return tickets.findByVehicleIdAndStatus(id, TicketStatus.ACTIVE).map(this::toDomain);
        }
        public Optional<ParkingTicket> findActiveByRegistration(String reg) {
            return vehicles.findByRegistrationNumber(reg)
                .flatMap(v -> tickets.findByVehicleIdAndStatus(v.id, TicketStatus.ACTIVE)).map(this::toDomain);
        }
        public List<ParkingTicket> findActive() {
            return tickets.findByStatusOrderByEntryTimeDesc(TicketStatus.ACTIVE).stream().map(this::toDomain).toList();
        }
        private List<ParkingTicket> filtered(String search, VehicleType type, TicketStatus status, LocalDate from, LocalDate to) {
            return tickets.findAll().stream().map(this::toDomain)
                .filter(t -> search == null || search.isBlank()
                    || t.getTicketNumber().toLowerCase().contains(search.toLowerCase())
                    || t.getRegistrationNumber().toLowerCase().contains(search.toLowerCase()))
                .filter(t -> type == null || t.getVehicleType() == type)
                .filter(t -> status == null || t.getStatus() == status)
                .filter(t -> from == null || !t.getEntryTime().toLocalDate().isBefore(from))
                .filter(t -> to == null || !t.getEntryTime().toLocalDate().isAfter(to))
                .sorted(Comparator.comparing(ParkingTicket::getEntryTime).reversed()).toList();
        }
        public List<ParkingTicket> history(String s, VehicleType t, TicketStatus st, LocalDate f, LocalDate to, int page, int size) {
            List<ParkingTicket> all = filtered(s, t, st, f, to);
            int start = Math.min(page * size, all.size());
            return all.subList(start, Math.min(start + size, all.size()));
        }
        public long historyCount(String s, VehicleType t, TicketStatus st, LocalDate f, LocalDate to) {
            return filtered(s, t, st, f, to).size();
        }
        public List<ParkingTicket> findCompletedBetween(LocalDateTime from, LocalDateTime to) {
            return tickets.findByStatusAndExitTimeBetweenOrderByExitTimeDesc(TicketStatus.COMPLETED, from, to)
                .stream().map(this::toDomain).toList();
        }
        public long countActive() { return tickets.countByStatus(TicketStatus.ACTIVE); }
    }

    @Component
    public static class PaymentAdapter implements PaymentPort {
        private final PaymentRepo repo;
        public PaymentAdapter(PaymentRepo repo) { this.repo = repo; }
        private Payment toDomain(PaymentEntity e) {
            return new Payment(e.id, e.ticketId, e.amount, e.paymentMethod, e.paymentStatus, e.paymentTime, e.idempotencyKey);
        }
        public Payment save(Payment p) {
            PaymentEntity e = new PaymentEntity();
            e.id = p.getId(); e.ticketId = p.getTicketId(); e.amount = p.getAmount(); e.paymentMethod = p.getPaymentMethod();
            e.paymentStatus = p.getPaymentStatus(); e.paymentTime = p.getPaymentTime(); e.idempotencyKey = p.getIdempotencyKey();
            repo.saveAndFlush(e); return p;
        }
        public Optional<Payment> findByIdempotencyKey(String key) { return repo.findByIdempotencyKey(key).map(this::toDomain); }
        public Optional<Payment> findSuccessfulByTicketId(UUID id) {
            return repo.findFirstByTicketIdAndPaymentStatus(id, PaymentStatus.SUCCESS).map(this::toDomain);
        }
        public BigDecimal revenueBetween(LocalDateTime from, LocalDateTime to) {
            BigDecimal v = repo.revenue(PaymentStatus.SUCCESS, from, to);
            return v == null ? BigDecimal.ZERO : v;
        }
        public List<Payment> successfulBetween(LocalDateTime from, LocalDateTime to) {
            return repo.findByPaymentStatusAndPaymentTimeBetween(PaymentStatus.SUCCESS, from, to).stream().map(this::toDomain).toList();
        }
    }

    @Component
    public static class PricingAdapter implements PricingPort {
        private final PricingRepo repo;
        public PricingAdapter(PricingRepo repo) { this.repo = repo; }
        private PricingPolicy toDomain(PricingRuleEntity e) {
            return new PricingPolicy(e.vehicleType, e.hourlyRate, e.peakMultiplier, e.weekendMultiplier, e.active);
        }
        public Optional<PricingPolicy> findByVehicleType(VehicleType type) { return repo.findByVehicleType(type).map(this::toDomain); }
        public List<PricingPolicy> findAll() {
            return repo.findAll().stream().map(this::toDomain)
                .sorted(Comparator.comparing(p -> p.vehicleType().ordinal())).toList();
        }
        public PricingPolicy save(PricingPolicy p) {
            PricingRuleEntity e = repo.findByVehicleType(p.vehicleType()).orElseGet(() -> {
                PricingRuleEntity n = new PricingRuleEntity(); n.id = UUID.randomUUID(); n.vehicleType = p.vehicleType(); return n;
            });
            e.hourlyRate = p.hourlyRate(); e.peakMultiplier = p.peakMultiplier();
            e.weekendMultiplier = p.weekendMultiplier(); e.active = p.active();
            repo.saveAndFlush(e); return p;
        }
    }

    @Component
    public static class SettingsAdapter implements SettingsPort {
        private final SettingRepo settings; private final LotRepo lots; private final FloorRepo floors; private final SlotRepo slots;
        public SettingsAdapter(SettingRepo settings, LotRepo lots, FloorRepo floors, SlotRepo slots) {
            this.settings = settings; this.lots = lots; this.floors = floors; this.slots = slots;
        }
        public String get(String key, String def) { return settings.findById(key).map(e -> e.value).orElse(def); }
        public void put(String key, String value) {
            AppSettingEntity e = settings.findById(key).orElseGet(() -> { AppSettingEntity n = new AppSettingEntity(); n.key = key; return n; });
            e.value = value; settings.saveAndFlush(e);
        }
        public Optional<ParkingLot> findLot() {
            return lots.findAll().stream().findFirst().map(e -> new ParkingLot(e.id, e.name, e.address, List.of()));
        }
        public void updateLot(String name, String address) {
            lots.findAll().stream().findFirst().ifPresent(e -> { e.name = name; e.address = address; lots.saveAndFlush(e); });
        }
    }
}
