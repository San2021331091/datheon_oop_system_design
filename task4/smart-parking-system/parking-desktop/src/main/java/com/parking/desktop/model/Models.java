package com.parking.desktop.model;


import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
public final class Models {
    private Models() {}
    public record Ticket(String id, String ticketNumber, String registrationNumber, String vehicleType, int floorNumber,
                         String slotNumber, LocalDateTime entryTime, LocalDateTime exitTime, Long durationMinutes,
                         BigDecimal hourlyRate, BigDecimal totalAmount, String status) {}
    public record Receipt(String ticketNumber, String registrationNumber, String vehicleType, int floorNumber,
                          String slotNumber, LocalDateTime entryTime, LocalDateTime exitTime, long parkingDurationMinutes,
                          long billableHours, BigDecimal hourlyRate, BigDecimal multiplier, BigDecimal totalAmount,
                          String paymentMethod, String paymentStatus, String ticketStatus, String receiptText) {}
    public record Estimate(String ticketNumber, String registrationNumber, String vehicleType, int floorNumber,
                           String slotNumber, LocalDateTime entryTime, long durationMinutes, long billableHours,
                           BigDecimal hourlyRate, BigDecimal multiplier, BigDecimal estimatedFee) {}
    public record Slot(String id, int floorNumber, String slotNumber, String slotType, String status,
                       boolean chargingEnabled, String vehicleRegistration) {}
    public record Floor(String id, int floorNumber, int totalSlots, int availableSlots, int occupiedSlots,
                        int outOfServiceSlots, double occupancyPercent, List<Slot> slots) {}
    public record DayRevenue(String date, BigDecimal revenue, long tickets) {}
    public record Overview(String lotName, int totalCapacity, int availableSlots, int occupiedSlots, int reservedSlots,
                           int outOfServiceSlots, long activeTickets, BigDecimal todayRevenue, String currency,
                           List<Floor> floors, List<Ticket> recentTickets, List<DayRevenue> weeklyRevenue) {}
    public record Pricing(String vehicleType, BigDecimal hourlyRate, BigDecimal peakMultiplier,
                          BigDecimal weekendMultiplier, boolean active) {}
    public record Revenue(String period, BigDecimal totalRevenue, long completedTickets, List<DayRevenue> days) {}
    public record VehicleStat(String vehicleType, long activeCount, long completedCount, BigDecimal revenue) {}
    public record Occupancy(int totalCapacity, int available, int occupied, int outOfService,
                            double utilizationPercent, List<Floor> floors) {}
    public record Settings(String lotName, String address, String currency, String allocationStrategy,
                           String theme, int floorCount, int totalSlots) {}
    public record Page<T>(List<T> items, long total, int page, int size) {}
}
