package com.parking.application.service;


import com.parking.application.dto.Dtos.*;
import com.parking.application.port.ParkingPorts.*;
import com.parking.domain.enums.VehicleType;
import com.parking.domain.model.ParkingTicket;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;
@Service
public class ReportService {
    private final TicketPort tickets; private final PaymentPort payments; private final ParkingFloorService floorService;
    public ReportService(TicketPort tickets, PaymentPort payments, ParkingFloorService floorService) {
        this.tickets = tickets; this.payments = payments; this.floorService = floorService;
    }
    @Transactional(readOnly = true)
    public RevenueReport revenue(String period) {
        LocalDate today = LocalDate.now();
        LocalDate from = switch (period == null ? "DAILY" : period.toUpperCase()) {
            case "WEEKLY" -> today.minusDays(6);
            case "MONTHLY" -> today.withDayOfMonth(1);
            default -> today;
        };
        List<DayRevenue> days = new ArrayList<>();
        BigDecimal total = BigDecimal.ZERO; long count = 0;
        for (LocalDate d = from; !d.isAfter(today); d = d.plusDays(1)) {
            var rev = payments.revenueBetween(d.atStartOfDay(), d.plusDays(1).atStartOfDay());
            long c = tickets.findCompletedBetween(d.atStartOfDay(), d.plusDays(1).atStartOfDay()).size();
            days.add(new DayRevenue(d.toString(), rev, c)); total = total.add(rev); count += c;
        }
        return new RevenueReport(period == null ? "DAILY" : period.toUpperCase(), total, count, days);
    }
    @Transactional(readOnly = true)
    public List<VehicleStat> vehicleStats() {
        List<ParkingTicket> active = tickets.findActive();
        List<ParkingTicket> completed = tickets.findCompletedBetween(LocalDate.now().minusYears(5).atStartOfDay(),
            LocalDate.now().plusDays(1).atStartOfDay());
        List<VehicleStat> out = new ArrayList<>();
        for (VehicleType type : VehicleType.values()) {
            long a = active.stream().filter(t -> t.getVehicleType() == type).count();
            var done = completed.stream().filter(t -> t.getVehicleType() == type).toList();
            BigDecimal rev = done.stream().map(t -> t.getTotalAmount() == null ? BigDecimal.ZERO : t.getTotalAmount())
                .reduce(BigDecimal.ZERO, BigDecimal::add);
            out.add(new VehicleStat(type, a, done.size(), rev));
        }
        return out;
    }
    @Transactional(readOnly = true)
    public OccupancyReport occupancy() {
        List<FloorView> floors = floorService.floors();
        int total = floors.stream().mapToInt(FloorView::totalSlots).sum();
        int available = floors.stream().mapToInt(FloorView::availableSlots).sum();
        int occupied = floors.stream().mapToInt(FloorView::occupiedSlots).sum();
        int oos = floors.stream().mapToInt(FloorView::outOfServiceSlots).sum();
        double util = total == 0 ? 0 : occupied * 100.0 / total;
        return new OccupancyReport(total, available, occupied, oos, util, floors);
    }
}
