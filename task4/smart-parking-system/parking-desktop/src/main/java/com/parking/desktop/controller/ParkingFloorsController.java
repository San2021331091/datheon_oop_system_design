package com.parking.desktop.controller;


import com.parking.application.service.ParkingFloorService;
import com.parking.application.service.ParkingSlotService;
import com.parking.desktop.model.ViewMapper;
import org.springframework.context.annotation.Scope;
import org.springframework.stereotype.Component;

import com.parking.desktop.model.Models.Floor;
import com.parking.desktop.model.Models.Slot;
import com.parking.desktop.util.Photos;
import com.parking.desktop.util.Ui;
import javafx.scene.image.ImageView;
import javafx.scene.layout.StackPane;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.VBox;
import java.util.List;
@Component
@Scope("prototype")
public class ParkingFloorsController {
    private final ParkingFloorService floorService;
    private final ParkingSlotService slotService;
    public ParkingFloorsController(ParkingFloorService floorService, ParkingSlotService slotService) {
        this.floorService = floorService; this.slotService = slotService;
    }
    @FXML private ComboBox<String> floorBox, typeBox, statusBox;
    @FXML private FlowPane slotGrid;
    @FXML private Label statusLabel, detailsLabel, occupancyLabel;
    @FXML private StackPane floorsPane;
    @FXML private ImageView floorsImage;
    private List<Floor> floors = List.of();
    private Slot selected;
    @FXML public void initialize() {
        floorsImage.setImage(Photos.load("/images/parking-lot.jpg"));
        Photos.coverBanner(floorsImage, floorsPane, 150);
        typeBox.getItems().setAll("All types", "MOTORCYCLE", "COMPACT", "LARGE", "EV_CHARGING");
        typeBox.setValue("All types");
        statusBox.getItems().setAll("All statuses", "AVAILABLE", "OCCUPIED", "RESERVED", "OUT_OF_SERVICE");
        statusBox.setValue("All statuses");
        floorBox.setOnAction(e -> render());
        typeBox.setOnAction(e -> render());
        statusBox.setOnAction(e -> render());
        load();
    }
    @FXML private void load() {
        Ui.async(() -> ViewMapper.floors(floorService.floors()), statusLabel, result -> {
            floors = result;
            floorBox.getItems().setAll(result.stream().map(f -> "Floor " + f.floorNumber()).toList());
            if (!floorBox.getItems().isEmpty() && floorBox.getValue() == null) floorBox.setValue(floorBox.getItems().get(0));
            render();
        });
    }
    private void render() {
        slotGrid.getChildren().clear();
        if (floors.isEmpty() || floorBox.getValue() == null) return;
        int floorNumber = Integer.parseInt(floorBox.getValue().replace("Floor ", ""));
        Floor floor = floors.stream().filter(f -> f.floorNumber() == floorNumber).findFirst().orElse(null);
        if (floor == null) return;
        occupancyLabel.setText(String.format("Floor %d occupancy: %.0f%% (%d of %d slots used)",
            floor.floorNumber(), floor.occupancyPercent(), floor.occupiedSlots(), floor.totalSlots()));
        for (Slot slot : floor.slots()) {
            if (!"All types".equals(typeBox.getValue()) && !typeBox.getValue().equals(slot.slotType())) continue;
            if (!"All statuses".equals(statusBox.getValue()) && !statusBox.getValue().equals(slot.status())) continue;
            Button card = new Button(slot.slotNumber() + "\n" + Ui.pretty(slot.slotType())
                + (slot.vehicleRegistration() != null ? "\n" + slot.vehicleRegistration() : ""));
            card.getStyleClass().addAll("slot-card", "slot-" + slot.status().toLowerCase().replace('_', '-'));
            if ("EV_CHARGING".equals(slot.slotType()) && "AVAILABLE".equals(slot.status()))
                card.getStyleClass().add("slot-ev");
            card.setOnAction(e -> select(slot));
            slotGrid.getChildren().add(card);
        }
        if (slotGrid.getChildren().isEmpty())
            slotGrid.getChildren().add(new Label("No slots match this filter."));
    }
    private void select(Slot slot) {
        selected = slot;
        detailsLabel.setText("Slot " + slot.slotNumber() + " · Floor " + slot.floorNumber() + " · "
            + Ui.pretty(slot.slotType()) + " · " + Ui.pretty(slot.status())
            + (slot.chargingEnabled() ? " · Charging available" : "")
            + (slot.vehicleRegistration() != null ? " · Vehicle " + slot.vehicleRegistration() : ""));
    }
    @FXML private void toggleOutOfService() {
        if (selected == null) { statusLabel.setText("Select a slot first."); return; }
        boolean out = !"OUT_OF_SERVICE".equals(selected.status());
        Ui.async(() -> ViewMapper.slot(slotService.setOutOfService(java.util.UUID.fromString(selected.id()), out)), statusLabel, s -> {
            statusLabel.setText("Slot " + s.slotNumber() + " is now " + Ui.pretty(s.status()) + ".");
            load();
        });
    }
}
