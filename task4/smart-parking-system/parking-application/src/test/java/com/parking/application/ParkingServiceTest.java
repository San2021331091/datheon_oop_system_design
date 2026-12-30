package com.parking.application;

import com.parking.application.dto.Dtos.EntryCommand;
import com.parking.application.dto.Dtos.ExitCommand;
import com.parking.application.dto.Dtos.ReceiptView;
import com.parking.application.dto.Dtos.TicketView;
import com.parking.application.port.ParkingPorts.PaymentPort;
import com.parking.application.port.ParkingPorts.PricingPort;
import com.parking.application.port.ParkingPorts.SettingsPort;
import com.parking.application.port.ParkingPorts.SlotPort;
import com.parking.application.port.ParkingPorts.TicketPort;
import com.parking.application.port.ParkingPorts.VehiclePort;
import com.parking.application.service.ParkingAllocationService;
import com.parking.application.service.ParkingService;
import com.parking.application.service.PaymentService;
import com.parking.application.service.PricingService;
import com.parking.application.service.ReceiptService;
import com.parking.application.service.TicketService;
import com.parking.application.service.VehicleService;
import com.parking.domain.enums.AllocationStrategyType;
import com.parking.domain.enums.PaymentMethod;
import com.parking.domain.enums.PaymentStatus;
import com.parking.domain.enums.SlotStatus;
import com.parking.domain.enums.SlotType;
import com.parking.domain.enums.TicketStatus;
import com.parking.domain.enums.VehicleType;
import com.parking.domain.exception.NoAvailableSlotException;
import com.parking.domain.exception.VehicleAlreadyParkedException;
import com.parking.domain.factory.VehicleFactory;
import com.parking.domain.model.ParkingFloor;
import com.parking.domain.model.ParkingSlot;
import com.parking.domain.model.ParkingTicket;
import com.parking.domain.model.Payment;
import com.parking.domain.model.Vehicle;
import com.parking.domain.strategy.PricingPolicy;
import com.parking.domain.strategy.SlotCompatibilityPolicy;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ParkingServiceTest {

    // Monday 2026-12-28 12:00 in Dhaka: weekday and off-peak, so the multiplier is 1.
    private static final ZoneId ZONE = ZoneId.of("Asia/Dhaka");
    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 28, 12, 0);
    private static final PricingPolicy COMPACT_POLICY = new PricingPolicy(VehicleType.COMPACT_CAR,
            new BigDecimal("50.00"), new BigDecimal("1.5000"), new BigDecimal("1.2500"), true);

    private VehiclePort vehicles;
    private SlotPort slots;
    private TicketPort tickets;
    private PaymentPort payments;
    private PricingPort pricing;
    private SettingsPort settings;
    private ParkingService parking;

    @BeforeEach
    void setUp() {
        vehicles = mock(VehiclePort.class);
        slots = mock(SlotPort.class);
        tickets = mock(TicketPort.class);
        payments = mock(PaymentPort.class);
        pricing = mock(PricingPort.class);
        settings = mock(SettingsPort.class);
        Clock clock = Clock.fixed(NOW.atZone(ZONE).toInstant(), ZONE);

        parking = new ParkingService(
                new VehicleService(vehicles, clock),
                new ParkingAllocationService(new SlotCompatibilityPolicy()),
                new PricingService(pricing),
                new PaymentService(payments, clock),
                new ReceiptService(),
                new TicketService(tickets, clock),
                slots, tickets, payments, settings, clock);

        when(settings.get(anyString(), anyString())).thenAnswer(inv -> inv.getArgument(1));
        when(pricing.findByVehicleType(VehicleType.COMPACT_CAR)).thenReturn(Optional.of(COMPACT_POLICY));
    }

    private ParkingSlot slot(String number, SlotType type, SlotStatus status) {
        return new ParkingSlot(UUID.randomUUID(), UUID.randomUUID(), 1, number, type, status,
                type == SlotType.EV_CHARGING, 0);
    }

    private ParkingTicket ticket(Vehicle vehicle, ParkingSlot slot, LocalDateTime entry, TicketStatus status) {
        return new ParkingTicket(UUID.randomUUID(), "PKG-2026-000007", vehicle.getId(),
                vehicle.getRegistrationNumber(), vehicle.getVehicleType(), slot.getId(), slot.getFloorId(),
                slot.getFloorNumber(), slot.getSlotNumber(), entry,
                status == TicketStatus.COMPLETED ? NOW : null, new BigDecimal("50.00"),
                status == TicketStatus.COMPLETED ? new BigDecimal("100.00") : null, status);
    }

    @Test
    void entryAllocatesSlotAndIssuesTicket() {
        ParkingSlot compact = slot("C-001", SlotType.COMPACT, SlotStatus.AVAILABLE);
        when(vehicles.findByRegistration("CAR-3001")).thenReturn(Optional.empty());
        when(vehicles.save(any(Vehicle.class))).thenAnswer(inv -> inv.getArgument(0));
        when(tickets.findActiveByVehicleId(any(UUID.class))).thenReturn(Optional.empty());
        when(slots.findAllFloors()).thenReturn(List.of(new ParkingFloor(UUID.randomUUID(), 1,
                List.of(slot("L-001", SlotType.LARGE, SlotStatus.AVAILABLE), compact))));
        when(slots.lockById(compact.getId())).thenReturn(Optional.of(compact));
        when(tickets.nextTicketSequence()).thenReturn(7L);
        when(tickets.save(any(ParkingTicket.class))).thenAnswer(inv -> inv.getArgument(0));

        TicketView view = parking.parkVehicle(new EntryCommand("car-3001", VehicleType.COMPACT_CAR,
                AllocationStrategyType.NEAREST, "Test Owner"));

        assertThat(view.ticketNumber()).isEqualTo("PKG-2026-000007");
        assertThat(view.registrationNumber()).isEqualTo("CAR-3001");
        assertThat(view.vehicleType()).isEqualTo(VehicleType.COMPACT_CAR);
        assertThat(view.floorNumber()).isEqualTo(1);
        assertThat(view.slotNumber()).isEqualTo("C-001");
        assertThat(view.entryTime()).isEqualTo(NOW);
        assertThat(view.hourlyRate()).isEqualByComparingTo("50.00");
        assertThat(view.status()).isEqualTo(TicketStatus.ACTIVE);
        assertThat(compact.getStatus()).isEqualTo(SlotStatus.OCCUPIED);
        verify(slots).updateStatus(compact.getId(), SlotStatus.OCCUPIED);

        ArgumentCaptor<ParkingTicket> saved = ArgumentCaptor.forClass(ParkingTicket.class);
        verify(tickets).save(saved.capture());
        assertThat(saved.getValue().getParkingSlotId()).isEqualTo(compact.getId());
        assertThat(saved.getValue().isActive()).isTrue();
    }

    @Test
    void entryWithAlreadyParkedVehicleIsRejected() {
        Vehicle vehicle = new VehicleFactory().createVehicle(VehicleType.COMPACT_CAR, "CAR-3002");
        ParkingSlot compact = slot("C-001", SlotType.COMPACT, SlotStatus.OCCUPIED);
        when(vehicles.findByRegistration("CAR-3002")).thenReturn(Optional.of(vehicle));
        when(tickets.findActiveByVehicleId(vehicle.getId()))
                .thenReturn(Optional.of(ticket(vehicle, compact, NOW.minusHours(1), TicketStatus.ACTIVE)));

        assertThatThrownBy(() -> parking.parkVehicle(new EntryCommand("CAR-3002", VehicleType.COMPACT_CAR,
                AllocationStrategyType.NEAREST, null)))
                .isInstanceOf(VehicleAlreadyParkedException.class)
                .hasMessageContaining("CAR-3002");

        verify(tickets, never()).save(any());
        verify(slots, never()).updateStatus(any(), any());
    }

    @Test
    void entryWithNoSuitableSlotIsRejected() {
        when(vehicles.findByRegistration("SUV-3003")).thenReturn(Optional.empty());
        when(vehicles.save(any(Vehicle.class))).thenAnswer(inv -> inv.getArgument(0));
        when(tickets.findActiveByVehicleId(any(UUID.class))).thenReturn(Optional.empty());
        when(pricing.findByVehicleType(VehicleType.LARGE_SUV)).thenReturn(Optional.of(new PricingPolicy(
                VehicleType.LARGE_SUV, new BigDecimal("80.00"), new BigDecimal("1.5000"),
                new BigDecimal("1.2500"), true)));
        // Only a compact slot is free; an SUV cannot use it, and the large slot is occupied.
        when(slots.findAllFloors()).thenReturn(List.of(new ParkingFloor(UUID.randomUUID(), 1, List.of(
                slot("C-001", SlotType.COMPACT, SlotStatus.AVAILABLE),
                slot("L-001", SlotType.LARGE, SlotStatus.OCCUPIED)))));

        assertThatThrownBy(() -> parking.parkVehicle(new EntryCommand("SUV-3003", VehicleType.LARGE_SUV,
                AllocationStrategyType.NEAREST, null)))
                .isInstanceOf(NoAvailableSlotException.class);

        verify(tickets, never()).save(any());
        verify(slots, never()).updateStatus(any(), any());
    }

    @Test
    void exitChargesCeilingHoursAndReleasesSlot() {
        Vehicle vehicle = new VehicleFactory().createVehicle(VehicleType.COMPACT_CAR, "CAR-3004");
        ParkingSlot compact = slot("C-001", SlotType.COMPACT, SlotStatus.OCCUPIED);
        // Entered 10:30, exits at fixed clock 12:00 -> 90 minutes -> 2 billable hours x 50 = 100.
        ParkingTicket active = ticket(vehicle, compact, NOW.minusMinutes(90), TicketStatus.ACTIVE);
        when(payments.findByIdempotencyKey("exit-key-1")).thenReturn(Optional.empty());
        when(tickets.findByTicketNumber("PKG-2026-000007")).thenReturn(Optional.of(active));
        when(payments.save(any(Payment.class))).thenAnswer(inv -> inv.getArgument(0));
        when(slots.lockById(compact.getId())).thenReturn(Optional.of(compact));

        ReceiptView receipt = parking.exitVehicle(new ExitCommand("PKG-2026-000007", null,
                PaymentMethod.CARD, "exit-key-1"));

        assertThat(receipt.ticketNumber()).isEqualTo("PKG-2026-000007");
        assertThat(receipt.registrationNumber()).isEqualTo("CAR-3004");
        assertThat(receipt.exitTime()).isEqualTo(NOW);
        assertThat(receipt.parkingDurationMinutes()).isEqualTo(90);
        assertThat(receipt.billableHours()).isEqualTo(2);
        assertThat(receipt.multiplier()).isEqualByComparingTo(BigDecimal.ONE);
        assertThat(receipt.totalAmount()).isEqualByComparingTo("100.00");
        assertThat(receipt.paymentMethod()).isEqualTo(PaymentMethod.CARD);
        assertThat(receipt.paymentStatus()).isEqualTo(PaymentStatus.SUCCESS);
        assertThat(receipt.ticketStatus()).isEqualTo(TicketStatus.COMPLETED);
        assertThat(receipt.receiptText()).contains("PKG-2026-000007").contains("100.00");

        assertThat(active.getStatus()).isEqualTo(TicketStatus.COMPLETED);
        assertThat(compact.getStatus()).isEqualTo(SlotStatus.AVAILABLE);
        verify(tickets).update(active);
        verify(slots).updateStatus(compact.getId(), SlotStatus.AVAILABLE);

        ArgumentCaptor<Payment> saved = ArgumentCaptor.forClass(Payment.class);
        verify(payments).save(saved.capture());
        assertThat(saved.getValue().getAmount()).isEqualByComparingTo("100.00");
        assertThat(saved.getValue().getPaymentStatus()).isEqualTo(PaymentStatus.SUCCESS);
        assertThat(saved.getValue().getIdempotencyKey()).isEqualTo("exit-key-1");
    }

    @Test
    void duplicateExitWithSameIdempotencyKeyReturnsSameReceiptWithoutChargingAgain() {
        Vehicle vehicle = new VehicleFactory().createVehicle(VehicleType.COMPACT_CAR, "CAR-3005");
        ParkingSlot compact = slot("C-001", SlotType.COMPACT, SlotStatus.OCCUPIED);
        ParkingTicket active = ticket(vehicle, compact, NOW.minusMinutes(90), TicketStatus.ACTIVE);
        AtomicReference<Payment> storedPayment = new AtomicReference<>();
        when(payments.findByIdempotencyKey("exit-key-2"))
                .thenAnswer(inv -> Optional.ofNullable(storedPayment.get()));
        when(payments.save(any(Payment.class))).thenAnswer(inv -> {
            Payment payment = inv.getArgument(0);
            storedPayment.set(payment);
            return payment;
        });
        when(tickets.findByTicketNumber("PKG-2026-000007")).thenReturn(Optional.of(active));
        when(slots.lockById(compact.getId())).thenReturn(Optional.of(compact));

        ExitCommand exit = new ExitCommand("PKG-2026-000007", null, PaymentMethod.CASH, "exit-key-2");
        ReceiptView first = parking.exitVehicle(exit);
        ReceiptView duplicate = parking.exitVehicle(exit);

        assertThat(duplicate.ticketNumber()).isEqualTo(first.ticketNumber());
        assertThat(duplicate.totalAmount()).isEqualByComparingTo(first.totalAmount());
        assertThat(duplicate.exitTime()).isEqualTo(first.exitTime());
        assertThat(duplicate.paymentStatus()).isEqualTo(PaymentStatus.SUCCESS);
        assertThat(duplicate.ticketStatus()).isEqualTo(TicketStatus.COMPLETED);
        // Charged and released exactly once despite the repeated exit call.
        verify(payments, times(1)).save(any(Payment.class));
        verify(tickets, times(1)).update(any(ParkingTicket.class));
        verify(slots, times(1)).updateStatus(compact.getId(), SlotStatus.AVAILABLE);
    }
}
