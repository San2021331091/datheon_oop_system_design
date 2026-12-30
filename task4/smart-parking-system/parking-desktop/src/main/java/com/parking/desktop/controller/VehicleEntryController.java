package com.parking.desktop.controller;


import com.parking.application.dto.Dtos.EntryCommand;
import com.parking.application.service.ParkingService;
import com.parking.application.service.SettingsService;
import com.parking.desktop.model.ViewMapper;
import com.parking.domain.enums.AllocationStrategyType;
import com.parking.domain.enums.VehicleType;
import org.springframework.context.annotation.Scope;
import org.springframework.stereotype.Component;

import com.parking.desktop.util.Photos;
import com.parking.desktop.util.Ui;
import javafx.scene.image.ImageView;
import javafx.fxml.FXML;
import javafx.scene.control.*;
@Component
@Scope("prototype")
public class VehicleEntryController {
    private final ParkingService parkingService;
    private final SettingsService settingsService;
    public VehicleEntryController(ParkingService parkingService, SettingsService settingsService) {
        this.parkingService = parkingService; this.settingsService = settingsService;
    }
    @FXML private TextField registrationField, ownerField;
    @FXML private ComboBox<String> vehicleTypeBox, strategyBox;
    @FXML private Label statusLabel, resultLabel;
    @FXML private TextArea ticketPreview;
    @FXML private Button parkButton;
    @FXML private ImageView motoImage, compactImage, suvImage, evImage;
    @FXML public void initialize() {
        motoImage.setImage(Photos.load("/images/vehicles/motorcycle.jpg"));
        compactImage.setImage(Photos.load("/images/vehicles/compact-car.jpg"));
        suvImage.setImage(Photos.load("/images/vehicles/suv.jpg"));
        evImage.setImage(Photos.load("/images/vehicles/ev-charging.jpg"));
        for (ImageView v : new ImageView[]{motoImage, compactImage, suvImage, evImage}) Photos.coverCard(v, 220, 130);
        vehicleTypeBox.getItems().setAll("MOTORCYCLE", "COMPACT_CAR", "LARGE_SUV", "ELECTRIC_VEHICLE");
        vehicleTypeBox.setValue("COMPACT_CAR");
        strategyBox.getItems().setAll("NEAREST", "BEST_FIT", "LOAD_BALANCED");
        strategyBox.setValue("NEAREST");
        Ui.async(() -> ViewMapper.settings(settingsService.getSettings()), null, s -> strategyBox.setValue(s.allocationStrategy()));
    }
    @FXML private void park() {
        String reg = registrationField.getText() == null ? "" : registrationField.getText().trim();
        if (reg.isBlank()) { statusLabel.setText("Enter the registration number."); return; }
        parkButton.setDisable(true);
        Ui.async(() -> ViewMapper.ticket(parkingService.parkVehicle(new EntryCommand(reg,
                VehicleType.valueOf(vehicleTypeBox.getValue()),
                AllocationStrategyType.valueOf(strategyBox.getValue()), ownerField.getText()))),
            statusLabel, t -> {
                parkButton.setDisable(false);
                resultLabel.setText("Parked on Floor " + t.floorNumber() + ", slot " + t.slotNumber());
                ticketPreview.setText("SMART PARKING LOT\nTicket No: " + t.ticketNumber()
                    + "\nRegistration: " + t.registrationNumber() + "\nVehicle Type: " + Ui.pretty(t.vehicleType())
                    + "\nFloor: " + t.floorNumber() + "   Slot: " + t.slotNumber()
                    + "\nEntry Time: " + Ui.time(t.entryTime()) + "\nStatus: ACTIVE\nKEEP THIS TICKET");
                statusLabel.setText("Vehicle parked successfully.");
            });
        // re-enable on error path via status listener fallback
        parkButton.disableProperty().addListener((o, a, b) -> {});
        javafx.animation.PauseTransition p = new javafx.animation.PauseTransition(javafx.util.Duration.seconds(3));
        p.setOnFinished(e -> parkButton.setDisable(false)); p.play();
    }
    @FXML private void reset() {
        registrationField.clear(); ownerField.clear(); resultLabel.setText(""); ticketPreview.clear(); statusLabel.setText("");
    }
}
