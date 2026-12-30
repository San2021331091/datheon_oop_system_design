package com.parking.infrastructure.configuration;


import com.parking.domain.enums.*;
import com.parking.infrastructure.entity.Entities.*;
import com.parking.infrastructure.repository.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.transaction.annotation.Transactional;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;
@Configuration
public class ParkingSeedConfiguration {
    /** Floor layout: motorcycle,compact,large,ev per floor, floors separated by ';'. */
    @Value("${parking.seed.layout:10,15,5,5;10,10,10,5;5,15,10,10}")
    private String layout;
    @Value("${parking.lot.name:Smart Parking Lot}")
    private String lotName;

    @Bean
    @Transactional
    ApplicationRunner seed(LotRepo lots, FloorRepo floors, SlotRepo slots, PricingRepo pricing,
                           SettingRepo settings, CounterRepo counter) {
        return args -> {
            if (counter.findById(1).isEmpty()) {
                TicketCounterEntity c = new TicketCounterEntity(); c.id = 1; c.currentValue = 0; counter.save(c);
            }
            if (pricing.count() == 0) {
                addRule(pricing, VehicleType.MOTORCYCLE, "20.00");
                addRule(pricing, VehicleType.COMPACT_CAR, "50.00");
                addRule(pricing, VehicleType.LARGE_SUV, "80.00");
                addRule(pricing, VehicleType.ELECTRIC_VEHICLE, "70.00");
            }
            putSetting(settings, "currency", "BDT");
            putSetting(settings, "allocation.strategy", "NEAREST");
            putSetting(settings, "theme", "light");
            if (lots.count() > 0) return;
            ParkingLotEntity lot = new ParkingLotEntity();
            lot.id = UUID.randomUUID(); lot.name = lotName; lot.address = ""; lot.createdAt = LocalDateTime.now();
            lots.save(lot);
            String[] floorSpecs = layout.split(";");
            for (int i = 0; i < floorSpecs.length; i++) {
                ParkingFloorEntity floor = new ParkingFloorEntity();
                floor.id = UUID.randomUUID(); floor.parkingLotId = lot.id; floor.floorNumber = i + 1;
                floors.save(floor);
                String[] counts = floorSpecs[i].split(",");
                addSlots(slots, floor.id, SlotType.MOTORCYCLE, "M", parse(counts, 0));
                addSlots(slots, floor.id, SlotType.COMPACT, "C", parse(counts, 1));
                addSlots(slots, floor.id, SlotType.LARGE, "L", parse(counts, 2));
                addSlots(slots, floor.id, SlotType.EV_CHARGING, "EV", parse(counts, 3));
            }
        };
    }
    private int parse(String[] counts, int idx) {
        return idx < counts.length ? Integer.parseInt(counts[idx].trim()) : 0;
    }
    private void addSlots(SlotRepo slots, UUID floorId, SlotType type, String prefix, int count) {
        for (int i = 1; i <= count; i++) {
            ParkingSlotEntity s = new ParkingSlotEntity();
            s.id = UUID.randomUUID(); s.floorId = floorId;
            s.slotNumber = String.format("%s-%03d", prefix, i);
            s.slotType = type; s.status = SlotStatus.AVAILABLE;
            s.chargingEnabled = type == SlotType.EV_CHARGING; s.version = 0;
            slots.save(s);
        }
    }
    private void addRule(PricingRepo pricing, VehicleType type, String rate) {
        PricingRuleEntity r = new PricingRuleEntity();
        r.id = UUID.randomUUID(); r.vehicleType = type; r.hourlyRate = new BigDecimal(rate);
        r.peakMultiplier = new BigDecimal("1.5000"); r.weekendMultiplier = new BigDecimal("1.2500"); r.active = true;
        pricing.save(r);
    }
    private void putSetting(SettingRepo settings, String key, String value) {
        if (settings.findById(key).isEmpty()) {
            AppSettingEntity e = new AppSettingEntity(); e.key = key; e.value = value; settings.save(e);
        }
    }
}
