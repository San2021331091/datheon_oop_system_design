package com.parking.api.controller;


import com.parking.api.request.Requests.*;
import com.parking.application.dto.Dtos.*;
import com.parking.application.port.ParkingPorts.SettingsPort;
import com.parking.application.service.*;
import com.parking.domain.enums.*;
import com.parking.domain.strategy.PricingPolicy;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
@RestController
@RequestMapping("/api")
public class ParkingController {
    private final ParkingService parking;
    private final ParkingFloorService floorService;
    private final ParkingSlotService slotService;
    private final TicketService ticketService;
    private final PricingService pricingService;
    private final ReportService reportService;
    private final SettingsPort settings;
    private final com.parking.application.port.ParkingPorts.TicketPort ticketPort;

    public ParkingController(ParkingService parking, ParkingFloorService floorService, ParkingSlotService slotService,
                             TicketService ticketService, PricingService pricingService, ReportService reportService,
                             SettingsPort settings, com.parking.application.port.ParkingPorts.TicketPort ticketPort) {
        this.parking = parking; this.floorService = floorService; this.slotService = slotService;
        this.ticketService = ticketService; this.pricingService = pricingService; this.reportService = reportService;
        this.settings = settings; this.ticketPort = ticketPort;
    }

    @GetMapping("/parking/overview") OverviewView overview() { return floorService.overview(ticketService); }
    @GetMapping("/parking/floors") List<FloorView> floors() { return floorService.floors(); }
    @GetMapping("/parking/slots") List<SlotView> slots() { return slotService.allSlots(); }
    @GetMapping("/parking/availability") OccupancyReport availability() { return reportService.occupancy(); }

    @PostMapping("/parking/entry")
    ResponseEntity<TicketView> entry(@Valid @RequestBody EntryRequest req) {
        TicketView view = parking.parkVehicle(new EntryCommand(req.registrationNumber(), req.vehicleType(),
            req.allocationStrategy(), req.ownerName()));
        return ResponseEntity.status(HttpStatus.CREATED).body(view);
    }
    @GetMapping("/parking/exit/estimate")
    EstimateView estimate(@RequestParam(required=false) String ticketNumber,
                          @RequestParam(required=false) String registrationNumber) {
        return parking.estimate(ticketNumber, registrationNumber);
    }
    @PostMapping("/parking/exit")
    ReceiptView exit(@Valid @RequestBody ExitRequest req) {
        return parking.exitVehicle(new ExitCommand(req.ticketNumber(), req.registrationNumber(),
            req.paymentMethod(), req.idempotencyKey()));
    }
    @PutMapping("/parking/slots/{id}/status")
    SlotView slotStatus(@PathVariable UUID id, @RequestBody SlotStatusRequest req) {
        return slotService.setOutOfService(id, req.outOfService());
    }

    @GetMapping("/tickets/active") List<TicketView> activeTickets() {
        return ticketService.active().stream().map(ticketService::view).toList();
    }
    @GetMapping("/tickets/history")
    PageView<TicketView> history(@RequestParam(required=false) String search,
                                 @RequestParam(required=false) VehicleType vehicleType,
                                 @RequestParam(required=false) TicketStatus status,
                                 @RequestParam(required=false) @DateTimeFormat(iso=DateTimeFormat.ISO.DATE) LocalDate from,
                                 @RequestParam(required=false) @DateTimeFormat(iso=DateTimeFormat.ISO.DATE) LocalDate to,
                                 @RequestParam(defaultValue="0") int page,
                                 @RequestParam(defaultValue="20") int size) {
        int safeSize = Math.min(Math.max(size, 1), 100);
        var items = ticketPort.history(search, vehicleType, status, from, to, Math.max(page,0), safeSize)
            .stream().map(ticketService::view).toList();
        return new PageView<>(items, ticketPort.historyCount(search, vehicleType, status, from, to), page, safeSize);
    }
    @GetMapping("/tickets/{ticketNumber}") TicketView ticket(@PathVariable String ticketNumber) {
        return ticketService.view(ticketService.byNumber(ticketNumber));
    }

    @GetMapping("/pricing") List<PricingView> pricing() {
        return pricingService.allPolicies().stream().map(p -> new PricingView(p.vehicleType(), p.hourlyRate(),
            p.peakMultiplier(), p.weekendMultiplier(), p.active())).toList();
    }
    @PutMapping("/pricing/{vehicleType}")
    PricingView updatePricing(@PathVariable VehicleType vehicleType, @Valid @RequestBody PricingUpdateRequest req) {
        PricingPolicy saved = pricingService.updatePolicy(new PricingPolicy(vehicleType, req.hourlyRate(),
            req.peakMultiplier(), req.weekendMultiplier(), req.active()));
        return new PricingView(saved.vehicleType(), saved.hourlyRate(), saved.peakMultiplier(), saved.weekendMultiplier(), saved.active());
    }

    @GetMapping("/reports/revenue") RevenueReport revenue(@RequestParam(defaultValue="DAILY") String period) {
        return reportService.revenue(period);
    }
    @GetMapping("/reports/occupancy") OccupancyReport occupancy() { return reportService.occupancy(); }
    @GetMapping("/reports/vehicles") List<VehicleStat> vehicles() { return reportService.vehicleStats(); }

    @GetMapping("/settings") SettingsView getSettings() {
        var floors = floorService.floors();
        var lot = settings.findLot();
        return new SettingsView(lot.map(l -> l.getName()).orElse("Smart Parking Lot"),
            lot.map(l -> l.getAddress()).orElse(""), settings.get("currency", "BDT"),
            parking.defaultStrategy(), settings.get("theme", "light"),
            floors.size(), floors.stream().mapToInt(FloorView::totalSlots).sum());
    }
    @PutMapping("/settings") SettingsView updateSettings(@RequestBody SettingsUpdateRequest req) {
        if (req.lotName() != null && !req.lotName().isBlank())
            settings.updateLot(req.lotName().trim(), req.address() == null ? "" : req.address().trim());
        if (req.currency() != null && !req.currency().isBlank()) settings.put("currency", req.currency().trim().toUpperCase());
        if (req.allocationStrategy() != null) settings.put("allocation.strategy", req.allocationStrategy().name());
        if (req.theme() != null && !req.theme().isBlank()) settings.put("theme", req.theme().trim());
        return getSettings();
    }
}
