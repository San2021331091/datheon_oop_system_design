package com.parking.application.service;


import com.parking.application.dto.Dtos.*;
import com.parking.application.port.ParkingPorts.*;
import com.parking.domain.enums.*;
import com.parking.domain.exception.*;
import com.parking.domain.factory.TicketFactory;
import com.parking.domain.model.*;
import com.parking.domain.strategy.PricingPolicy;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
@Service
public class ParkingService {
    private final VehicleService vehicleService;
    private final ParkingAllocationService allocationService;
    private final PricingService pricingService;
    private final PaymentService paymentService;
    private final ReceiptService receiptService;
    private final TicketService ticketService;
    private final SlotPort slots; private final TicketPort tickets; private final PaymentPort payments;
    private final SettingsPort settings; private final Clock clock;
    private final TicketFactory ticketFactory = new TicketFactory();

    public ParkingService(VehicleService vehicleService, ParkingAllocationService allocationService,
                          PricingService pricingService, PaymentService paymentService, ReceiptService receiptService,
                          TicketService ticketService, SlotPort slots, TicketPort tickets, PaymentPort payments,
                          SettingsPort settings, Clock clock) {
        this.vehicleService = vehicleService; this.allocationService = allocationService; this.pricingService = pricingService;
        this.paymentService = paymentService; this.receiptService = receiptService; this.ticketService = ticketService;
        this.slots = slots; this.tickets = tickets; this.payments = payments; this.settings = settings; this.clock = clock;
    }

    public AllocationStrategyType defaultStrategy() {
        try { return AllocationStrategyType.valueOf(settings.get("allocation.strategy", "NEAREST")); }
        catch (Exception e) { return AllocationStrategyType.NEAREST; }
    }
    public String currency() { return settings.get("currency", "BDT"); }

    @Transactional
    public TicketView parkVehicle(EntryCommand cmd) {
        if (cmd.vehicleType() == null) throw new InvalidVehicleException("Select a vehicle type.");
        Vehicle vehicle;
        try {
            vehicle = vehicleService.getOrCreate(cmd.registrationNumber(), cmd.vehicleType(), cmd.ownerName());
        } catch (DataIntegrityViolationException e) {
            // A concurrent entry for the same new registration inserted the vehicle first.
            String registration = cmd.registrationNumber() == null ? ""
                    : cmd.registrationNumber().trim().toUpperCase();
            throw new VehicleAlreadyParkedException("Vehicle " + registration
                    + " already has an active parking session.");
        }
        if (vehicle.getVehicleType() != cmd.vehicleType())
            throw new InvalidVehicleException("Registration " + vehicle.getRegistrationNumber()
                + " is already registered as " + vehicle.getVehicleType() + ".");
        tickets.findActiveByVehicleId(vehicle.getId()).ifPresent(t -> {
            throw new VehicleAlreadyParkedException("Vehicle " + vehicle.getRegistrationNumber()
                + " already has an active parking ticket (" + t.getTicketNumber() + ").");
        });
        PricingPolicy policy = pricingService.policyFor(cmd.vehicleType());
        AllocationStrategyType strategy = cmd.allocationStrategy() == null ? defaultStrategy() : cmd.allocationStrategy();
        LocalDateTime now = LocalDateTime.now(clock);
        // Retry loop: lock the chosen slot row, re-check, and only then occupy it.
        for (int attempt = 0; attempt < 25; attempt++) {
            List<ParkingFloor> floors = slots.findAllFloors();
            ParkingSlot chosen = allocationService.allocate(vehicle, floors, strategy)
                .orElseThrow(() -> new NoAvailableSlotException("No suitable parking slot available."));
            ParkingSlot locked = slots.lockById(chosen.getId())
                .orElseThrow(() -> new NoAvailableSlotException("No suitable parking slot available."));
            if (!locked.isAvailable()) continue;
            locked.occupy();
            slots.updateStatus(locked.getId(), SlotStatus.OCCUPIED);
            String number = TicketFactory.formatTicketNumber(now.getYear(), tickets.nextTicketSequence());
            ParkingTicket ticket = ticketFactory.create(number, vehicle, locked, now, policy.hourlyRate());
            try {
                tickets.save(ticket);
            } catch (DataIntegrityViolationException e) {
                throw new VehicleAlreadyParkedException("Vehicle " + vehicle.getRegistrationNumber()
                    + " already has an active parking session.");
            }
            return ticketService.view(ticket);
        }
        throw new NoAvailableSlotException("No suitable parking slot available.");
    }

    @Transactional(readOnly = true)
    public EstimateView estimate(String ticketNumber, String registrationNumber) {
        ParkingTicket t = resolveActive(ticketNumber, registrationNumber);
        LocalDateTime now = LocalDateTime.now(clock);
        PricingService.Quote q = pricingService.quote(t.getVehicleType(), t.getHourlyRate(), t.getEntryTime(), now);
        return new EstimateView(t.getTicketNumber(), t.getRegistrationNumber(), t.getVehicleType(), t.getFloorNumber(),
            t.getSlotNumber(), t.getEntryTime(), t.durationMinutes(now), q.billableHours(), t.getHourlyRate(),
            q.multiplier(), q.fee());
    }

    @Transactional
    public ReceiptView exitVehicle(ExitCommand cmd) {
        String key = cmd.idempotencyKey() == null || cmd.idempotencyKey().isBlank()
            ? UUID.randomUUID().toString() : cmd.idempotencyKey().trim();
        var prior = payments.findByIdempotencyKey(key);
        if (prior.isPresent() && prior.get().getPaymentStatus() == PaymentStatus.SUCCESS) {
            ParkingTicket done = ticketService.byNumber(cmd.ticketNumber());
            PricingService.Quote q = pricingService.quote(done.getVehicleType(), done.getHourlyRate(),
                done.getEntryTime(), done.getExitTime());
            return receiptService.receipt(done, prior.get(), q.billableHours(), q.multiplier(), currency());
        }
        ParkingTicket ticket = resolveActive(cmd.ticketNumber(), cmd.registrationNumber());
        LocalDateTime now = LocalDateTime.now(clock);
        PricingService.Quote quote = pricingService.quote(ticket.getVehicleType(), ticket.getHourlyRate(), ticket.getEntryTime(), now);
        Payment payment = paymentService.process(ticket, quote.fee(), cmd.paymentMethod(), key);
        ticket.complete(now, quote.fee());
        tickets.update(ticket);
        slots.lockById(ticket.getParkingSlotId()).ifPresent(slot -> {
            if (slot.getStatus() == SlotStatus.OCCUPIED || slot.getStatus() == SlotStatus.RESERVED) {
                slot.release(); slots.updateStatus(slot.getId(), SlotStatus.AVAILABLE);
            }
        });
        return receiptService.receipt(ticket, payment, quote.billableHours(), quote.multiplier(), currency());
    }

    private ParkingTicket resolveActive(String ticketNumber, String registrationNumber) {
        ParkingTicket t;
        if (ticketNumber != null && !ticketNumber.isBlank()) t = ticketService.byNumber(ticketNumber);
        else if (registrationNumber != null && !registrationNumber.isBlank())
            t = tickets.findActiveByRegistration(registrationNumber.trim().toUpperCase())
                .orElseThrow(() -> new TicketNotFoundException("No active ticket for registration " + registrationNumber + "."));
        else throw new TicketNotFoundException("Enter a ticket number or registration number.");
        if (!t.isActive()) throw new TicketAlreadyCompletedException("Ticket " + t.getTicketNumber() + " is already " + t.getStatus() + ".");
        return t;
    }
}
