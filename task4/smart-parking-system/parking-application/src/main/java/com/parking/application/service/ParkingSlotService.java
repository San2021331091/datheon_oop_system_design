package com.parking.application.service;


import com.parking.application.dto.Dtos.FloorView;
import com.parking.application.dto.Dtos.SlotView;
import org.springframework.stereotype.Service;
import java.util.List;
import java.util.UUID;
@Service
public class ParkingSlotService {
    private final ParkingFloorService floors;
    public ParkingSlotService(ParkingFloorService floors) { this.floors = floors; }
    public List<SlotView> allSlots() { return floors.floors().stream().flatMap(f -> f.slots().stream()).toList(); }
    public SlotView setOutOfService(UUID id, boolean out) { return floors.setOutOfService(id, out); }
    public List<FloorView> floors() { return floors.floors(); }
}
