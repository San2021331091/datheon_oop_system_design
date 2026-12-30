package com.parking.application.dto;


import com.parking.domain.enums.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
public final class Dtos {
    private Dtos() {}
    public record EntryCommand(String registrationNumber, VehicleType vehicleType, AllocationStrategyType allocationStrategy, String ownerName) {}
    public record TicketView(UUID id, String ticketNumber, String registrationNumber, VehicleType vehicleType,
                             int floorNumber, String slotNumber, LocalDateTime entryTime, LocalDateTime exitTime,
                             Long durationMinutes, BigDecimal hourlyRate, BigDecimal totalAmount, TicketStatus status) {}
    public record ExitCommand(String ticketNumber, String registrationNumber, PaymentMethod paymentMethod, String idempotencyKey) {}
    public record ReceiptView(String ticketNumber, String registrationNumber, VehicleType vehicleType, int floorNumber,
                              String slotNumber, LocalDateTime entryTime, LocalDateTime exitTime, long parkingDurationMinutes,
                              long billableHours, BigDecimal hourlyRate, BigDecimal multiplier, BigDecimal totalAmount,
                              PaymentMethod paymentMethod, PaymentStatus paymentStatus, TicketStatus ticketStatus, String receiptText) {}
    public record EstimateView(String ticketNumber, String registrationNumber, VehicleType vehicleType, int floorNumber,
                               String slotNumber, LocalDateTime entryTime, long durationMinutes, long billableHours,
                               BigDecimal hourlyRate, BigDecimal multiplier, BigDecimal estimatedFee) {}
    public record SlotView(UUID id, int floorNumber, String slotNumber, SlotType slotType, SlotStatus status,
                           boolean chargingEnabled, String vehicleRegistration) {}
    public record FloorView(UUID id, int floorNumber, int totalSlots, int availableSlots, int occupiedSlots,
                            int outOfServiceSlots, double occupancyPercent, List<SlotView> slots) {}
    public record OverviewView(String lotName, int totalCapacity, int availableSlots, int occupiedSlots, int reservedSlots,
                               int outOfServiceSlots, long activeTickets, BigDecimal todayRevenue, String currency,
                               List<FloorView> floors, List<TicketView> recentTickets, List<DayRevenue> weeklyRevenue) {}
    public record DayRevenue(String date, BigDecimal revenue, long tickets) {}
    public record PricingView(VehicleType vehicleType, BigDecimal hourlyRate, BigDecimal peakMultiplier,
                              BigDecimal weekendMultiplier, boolean active) {}
    public record RevenueReport(String period, BigDecimal totalRevenue, long completedTickets, List<DayRevenue> days) {}
    public record VehicleStat(VehicleType vehicleType, long activeCount, long completedCount, BigDecimal revenue) {}
    public record OccupancyReport(int totalCapacity, int available, int occupied, int outOfService, double utilizationPercent,
                                  List<FloorView> floors) {}
    public record SettingsView(String lotName, String address, String currency, AllocationStrategyType allocationStrategy,
                               String theme, int floorCount, int totalSlots) {}
    public record PageView<T>(List<T> items, long total, int page, int size) {}
}
