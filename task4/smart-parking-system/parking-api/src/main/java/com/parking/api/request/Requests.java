package com.parking.api.request;


import com.parking.domain.enums.*;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;
public final class Requests {
    private Requests() {}
    public record EntryRequest(@NotBlank String registrationNumber, @NotNull VehicleType vehicleType,
                               AllocationStrategyType allocationStrategy, String ownerName) {}
    public record ExitRequest(String ticketNumber, String registrationNumber,
                              @NotNull PaymentMethod paymentMethod, String idempotencyKey) {}
    public record PricingUpdateRequest(@NotNull BigDecimal hourlyRate, @NotNull BigDecimal peakMultiplier,
                                       @NotNull BigDecimal weekendMultiplier, boolean active) {}
    public record SlotStatusRequest(boolean outOfService) {}
    public record SettingsUpdateRequest(String lotName, String address, String currency,
                                        AllocationStrategyType allocationStrategy, String theme) {}
}
