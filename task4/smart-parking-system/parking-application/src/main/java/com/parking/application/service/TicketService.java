package com.parking.application.service;


import com.parking.application.dto.Dtos.PageView;
import com.parking.application.dto.Dtos.TicketView;
import com.parking.domain.enums.TicketStatus;
import com.parking.domain.enums.VehicleType;
import com.parking.application.port.ParkingPorts.TicketPort;
import com.parking.domain.exception.TicketNotFoundException;
import com.parking.domain.model.ParkingTicket;
import org.springframework.stereotype.Service;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;
@Service
public class TicketService {
    private final TicketPort tickets; private final Clock clock;
    public TicketService(TicketPort tickets, Clock clock) { this.tickets = tickets; this.clock = clock; }
    public ParkingTicket byNumber(String ticketNumber) {
        return tickets.findByTicketNumber(ticketNumber == null ? "" : ticketNumber.trim().toUpperCase())
            .orElseThrow(() -> new TicketNotFoundException("Ticket not found: " + ticketNumber));
    }
    public List<ParkingTicket> active() { return tickets.findActive(); }
    public PageView<TicketView> history(String search, VehicleType type, TicketStatus status, int page, int size) {
        int safePage = Math.max(page, 0);
        int safeSize = Math.min(Math.max(size, 1), 100);
        var items = tickets.history(search, type, status, null, null, safePage, safeSize)
            .stream().map(this::view).toList();
        return new PageView<>(items, tickets.historyCount(search, type, status, null, null), safePage, safeSize);
    }
    public TicketView view(ParkingTicket t) {
        return new TicketView(t.getId(), t.getTicketNumber(), t.getRegistrationNumber(), t.getVehicleType(),
            t.getFloorNumber(), t.getSlotNumber(), t.getEntryTime(), t.getExitTime(),
            t.durationMinutes(LocalDateTime.now(clock)), t.getHourlyRate(), t.getTotalAmount(), t.getStatus());
    }
}
