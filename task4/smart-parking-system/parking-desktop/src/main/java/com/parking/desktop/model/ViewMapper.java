package com.parking.desktop.model;


import com.parking.application.dto.Dtos.*;
import com.parking.desktop.model.Models.*;
import java.util.List;

/** Maps application DTOs (enums/UUIDs) to the desktop view models (plain strings) the screens already use. */
public final class ViewMapper {
    private ViewMapper() {}

    private static String name(Enum<?> e) { return e == null ? null : e.name(); }

    public static Ticket ticket(TicketView t) {
        return new Ticket(t.id() == null ? null : t.id().toString(), t.ticketNumber(), t.registrationNumber(),
            name(t.vehicleType()), t.floorNumber(), t.slotNumber(), t.entryTime(), t.exitTime(),
            t.durationMinutes(), t.hourlyRate(), t.totalAmount(), name(t.status()));
    }
    public static Receipt receipt(ReceiptView r) {
        return new Receipt(r.ticketNumber(), r.registrationNumber(), name(r.vehicleType()), r.floorNumber(),
            r.slotNumber(), r.entryTime(), r.exitTime(), r.parkingDurationMinutes(), r.billableHours(),
            r.hourlyRate(), r.multiplier(), r.totalAmount(), name(r.paymentMethod()), name(r.paymentStatus()),
            name(r.ticketStatus()), r.receiptText());
    }
    public static Estimate estimate(EstimateView e) {
        return new Estimate(e.ticketNumber(), e.registrationNumber(), name(e.vehicleType()), e.floorNumber(),
            e.slotNumber(), e.entryTime(), e.durationMinutes(), e.billableHours(), e.hourlyRate(),
            e.multiplier(), e.estimatedFee());
    }
    public static Slot slot(SlotView s) {
        return new Slot(s.id() == null ? null : s.id().toString(), s.floorNumber(), s.slotNumber(),
            name(s.slotType()), name(s.status()), s.chargingEnabled(), s.vehicleRegistration());
    }
    public static Floor floor(FloorView f) {
        return new Floor(f.id() == null ? null : f.id().toString(), f.floorNumber(), f.totalSlots(),
            f.availableSlots(), f.occupiedSlots(), f.outOfServiceSlots(), f.occupancyPercent(),
            f.slots().stream().map(ViewMapper::slot).toList());
    }
    public static List<Floor> floors(List<FloorView> floors) {
        return floors.stream().map(ViewMapper::floor).toList();
    }
    public static Models.DayRevenue toDayRevenue(com.parking.application.dto.Dtos.DayRevenue d) {
        return new Models.DayRevenue(d.date(), d.revenue(), d.tickets());
    }
    public static Overview overview(OverviewView o) {
        return new Overview(o.lotName(), o.totalCapacity(), o.availableSlots(), o.occupiedSlots(),
            o.reservedSlots(), o.outOfServiceSlots(), o.activeTickets(), o.todayRevenue(), o.currency(),
            floors(o.floors()), o.recentTickets().stream().map(ViewMapper::ticket).toList(),
            o.weeklyRevenue().stream().map(ViewMapper::toDayRevenue).toList());
    }
    public static Pricing pricing(PricingView p) {
        return new Pricing(name(p.vehicleType()), p.hourlyRate(), p.peakMultiplier(), p.weekendMultiplier(), p.active());
    }
    public static Revenue revenue(RevenueReport r) {
        return new Revenue(r.period(), r.totalRevenue(), r.completedTickets(),
            r.days().stream().map(ViewMapper::toDayRevenue).toList());
    }
    public static Models.VehicleStat toVehicleStat(com.parking.application.dto.Dtos.VehicleStat s) {
        return new Models.VehicleStat(name(s.vehicleType()), s.activeCount(), s.completedCount(), s.revenue());
    }
    public static Occupancy occupancy(OccupancyReport o) {
        return new Occupancy(o.totalCapacity(), o.available(), o.occupied(), o.outOfService(),
            o.utilizationPercent(), floors(o.floors()));
    }
    public static Settings settings(SettingsView s) {
        return new Settings(s.lotName(), s.address(), s.currency(), name(s.allocationStrategy()),
            s.theme(), s.floorCount(), s.totalSlots());
    }
    public static Page<Ticket> ticketPage(PageView<TicketView> p) {
        return new Page<>(p.items().stream().map(ViewMapper::ticket).toList(), p.total(), p.page(), p.size());
    }
}
