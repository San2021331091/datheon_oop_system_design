package com.parking.application.service;


import com.parking.application.dto.Dtos.ReceiptView;
import com.parking.domain.model.Payment;
import com.parking.domain.model.ParkingTicket;
import org.springframework.stereotype.Service;
import java.math.BigDecimal;
import java.time.format.DateTimeFormatter;
@Service
public class ReceiptService {
    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("dd MMM yyyy, hh:mm a");
    private static final String LINE = "-----------------------------------\n";
    public ReceiptView receipt(ParkingTicket t, Payment p, long billableHours, BigDecimal multiplier, String currency) {
        String text = LINE + "        SMART PARKING LOT\n" + LINE
            + "Ticket No: " + t.getTicketNumber() + "\nRegistration: " + t.getRegistrationNumber()
            + "\nVehicle Type: " + t.getVehicleType() + "\nFloor: " + t.getFloorNumber() + "   Slot: " + t.getSlotNumber()
            + "\nEntry: " + FMT.format(t.getEntryTime())
            + "\nExit: " + (t.getExitTime() == null ? "-" : FMT.format(t.getExitTime()))
            + "\nDuration: " + t.durationMinutes(t.getExitTime()) + " minutes (" + billableHours + " billable hour(s))"
            + "\nRate: " + currency + " " + t.getHourlyRate() + "/hour  x" + multiplier
            + "\nTotal Paid: " + currency + " " + t.getTotalAmount() + " (" + p.getPaymentMethod() + ")"
            + "\nStatus: " + t.getStatus() + "\n" + LINE + "     THANK YOU FOR PARKING\n" + LINE;
        return new ReceiptView(t.getTicketNumber(), t.getRegistrationNumber(), t.getVehicleType(), t.getFloorNumber(),
            t.getSlotNumber(), t.getEntryTime(), t.getExitTime(), t.durationMinutes(t.getExitTime()), billableHours,
            t.getHourlyRate(), multiplier, t.getTotalAmount(), p.getPaymentMethod(), p.getPaymentStatus(), t.getStatus(), text);
    }
    public String ticketPreview(ParkingTicket t) {
        return LINE + "        SMART PARKING LOT\n" + LINE
            + "Ticket No: " + t.getTicketNumber() + "\nRegistration: " + t.getRegistrationNumber()
            + "\nVehicle Type: " + t.getVehicleType() + "\nFloor: " + t.getFloorNumber() + "   Slot: " + t.getSlotNumber()
            + "\nEntry Time: " + FMT.format(t.getEntryTime()) + "\nStatus: ACTIVE\n" + LINE
            + "        KEEP THIS TICKET\n" + LINE;
    }
}
