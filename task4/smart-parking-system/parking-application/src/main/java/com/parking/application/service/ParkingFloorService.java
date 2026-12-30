package com.parking.application.service;


import com.parking.application.dto.Dtos.*;
import com.parking.application.port.ParkingPorts.*;
import com.parking.domain.enums.SlotStatus;
import com.parking.domain.exception.InvalidParkingSlotException;
import com.parking.domain.model.ParkingFloor;
import com.parking.domain.model.ParkingSlot;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
@Service
public class ParkingFloorService {
    private final SlotPort slots; private final TicketPort tickets; private final PaymentPort payments; private final SettingsPort settings;
    public ParkingFloorService(SlotPort slots, TicketPort tickets, PaymentPort payments, SettingsPort settings) {
        this.slots = slots; this.tickets = tickets; this.payments = payments; this.settings = settings;
    }
    @Transactional(readOnly = true)
    public List<FloorView> floors() {
        Map<UUID, String> activeBySlot = tickets.findActive().stream()
            .collect(Collectors.toMap(t -> t.getParkingSlotId(), t -> t.getRegistrationNumber(), (a, b) -> a));
        return slots.findAllFloors().stream().map(f -> floorView(f, activeBySlot)).toList();
    }
    private FloorView floorView(ParkingFloor f, Map<UUID, String> activeBySlot) {
        List<SlotView> views = f.getSlots().stream().map(s -> new SlotView(s.getId(), s.getFloorNumber(), s.getSlotNumber(),
            s.getSlotType(), s.getStatus(), s.isChargingEnabled(), activeBySlot.get(s.getId()))).toList();
        int available = (int) f.getSlots().stream().filter(ParkingSlot::isAvailable).count();
        int occupied = (int) f.getSlots().stream().filter(s -> s.getStatus() == SlotStatus.OCCUPIED).count();
        int oos = (int) f.getSlots().stream().filter(s -> s.getStatus() == SlotStatus.OUT_OF_SERVICE).count();
        return new FloorView(f.getId(), f.getFloorNumber(), f.getTotalSlots(), available, occupied, oos, f.occupancyPercent(), views);
    }
    @Transactional
    public SlotView setOutOfService(UUID slotId, boolean out) {
        ParkingSlot slot = slots.lockById(slotId)
            .orElseThrow(() -> new InvalidParkingSlotException("Parking slot not found."));
        slot.setOutOfService(out);
        slots.updateStatus(slotId, slot.getStatus());
        return new SlotView(slot.getId(), slot.getFloorNumber(), slot.getSlotNumber(), slot.getSlotType(),
            slot.getStatus(), slot.isChargingEnabled(), null);
    }
    @Transactional(readOnly = true)
    public OverviewView overview(TicketService ticketService) {
        List<FloorView> floors = floors();
        int total = floors.stream().mapToInt(FloorView::totalSlots).sum();
        int available = floors.stream().mapToInt(FloorView::availableSlots).sum();
        int occupied = floors.stream().mapToInt(FloorView::occupiedSlots).sum();
        int oos = floors.stream().mapToInt(FloorView::outOfServiceSlots).sum();
        LocalDate today = LocalDate.now();
        var todayRevenue = payments.revenueBetween(today.atStartOfDay(), today.plusDays(1).atStartOfDay());
        List<TicketView> recent = tickets.history(null, null, null, null, null, 0, 8).stream().map(ticketService::view).toList();
        List<DayRevenue> weekly = new java.util.ArrayList<>();
        for (int i = 6; i >= 0; i--) {
            LocalDate d = today.minusDays(i);
            var rev = payments.revenueBetween(d.atStartOfDay(), d.plusDays(1).atStartOfDay());
            long count = tickets.findCompletedBetween(d.atStartOfDay(), d.plusDays(1).atStartOfDay()).size();
            weekly.add(new DayRevenue(d.toString(), rev, count));
        }
        String lotName = settings.findLot().map(l -> l.getName()).orElse("Smart Parking Lot");
        return new OverviewView(lotName, total, available, occupied, 0, oos, tickets.countActive(),
            todayRevenue, settings.get("currency", "BDT"), floors, recent, weekly);
    }
}
