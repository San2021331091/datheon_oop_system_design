package com.parking.application.service;


import com.parking.application.dto.Dtos.FloorView;
import com.parking.application.dto.Dtos.SettingsView;
import com.parking.application.port.ParkingPorts.SettingsPort;
import com.parking.domain.enums.AllocationStrategyType;
import org.springframework.stereotype.Service;

/** Lot settings (name, address, currency, allocation strategy, theme) for desktop and API callers. */
@Service
public class SettingsService {
    private final SettingsPort settings;
    private final ParkingService parking;
    private final ParkingFloorService floorService;

    public SettingsService(SettingsPort settings, ParkingService parking, ParkingFloorService floorService) {
        this.settings = settings; this.parking = parking; this.floorService = floorService;
    }

    public SettingsView getSettings() {
        var floors = floorService.floors();
        var lot = settings.findLot();
        return new SettingsView(lot.map(l -> l.getName()).orElse("Smart Parking Lot"),
            lot.map(l -> l.getAddress()).orElse(""), settings.get("currency", "BDT"),
            parking.defaultStrategy(), settings.get("theme", "light"),
            floors.size(), floors.stream().mapToInt(FloorView::totalSlots).sum());
    }

    public SettingsView updateSettings(String lotName, String address, String currency,
                                       AllocationStrategyType allocationStrategy, String theme) {
        if (lotName != null && !lotName.isBlank())
            settings.updateLot(lotName.trim(), address == null ? "" : address.trim());
        if (currency != null && !currency.isBlank()) settings.put("currency", currency.trim().toUpperCase());
        if (allocationStrategy != null) settings.put("allocation.strategy", allocationStrategy.name());
        if (theme != null && !theme.isBlank()) settings.put("theme", theme.trim());
        return getSettings();
    }
}
