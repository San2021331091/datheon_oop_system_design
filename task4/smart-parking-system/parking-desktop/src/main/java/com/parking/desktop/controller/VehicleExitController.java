package com.parking.desktop.controller;


import com.parking.application.dto.Dtos.ExitCommand;
import com.parking.application.service.ParkingService;
import com.parking.desktop.config.AppContext;
import com.parking.desktop.model.ViewMapper;
import com.parking.domain.enums.PaymentMethod;
import org.springframework.context.annotation.Scope;
import org.springframework.stereotype.Component;

import com.parking.desktop.model.Models.Estimate;
import com.parking.desktop.util.Photos;
import com.parking.desktop.util.Ui;
import javafx.scene.image.ImageView;
import javafx.scene.layout.StackPane;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import java.util.UUID;
@Component
@Scope("prototype")
public class VehicleExitController {
    private final ParkingService parkingService;
    public VehicleExitController(ParkingService parkingService) { this.parkingService = parkingService; }
    @FXML private TextField ticketField, registrationField;
    @FXML private ComboBox<String> paymentBox;
    @FXML private Label statusLabel, detailsLabel;
    @FXML private TextArea receiptArea;
    @FXML private Button confirmButton;
    @FXML private StackPane exitPane;
    @FXML private ImageView exitImage;
    private Estimate estimate;
    private String idempotencyKey = UUID.randomUUID().toString();
    @FXML public void initialize() {
        exitImage.setImage(Photos.load("/images/exit.jpg"));
        Photos.coverBanner(exitImage, exitPane, 150);
        paymentBox.getItems().setAll("CASH", "CARD", "DIGITAL_WALLET");
        paymentBox.setValue("CASH");
        confirmButton.setDisable(true);
    }
    @FXML private void search() {
        Ui.async(() -> ViewMapper.estimate(parkingService.estimate(ticketField.getText().trim(), registrationField.getText().trim())),
            statusLabel, e -> {
                estimate = e; idempotencyKey = UUID.randomUUID().toString();
                detailsLabel.setText(e.registrationNumber() + " · " + Ui.pretty(e.vehicleType())
                    + " · Floor " + e.floorNumber() + " slot " + e.slotNumber()
                    + "\nEntry: " + Ui.time(e.entryTime()) + " · Duration: " + e.durationMinutes() + " min ("
                    + e.billableHours() + " billable hour(s))"
                    + "\nRate: " + Ui.money(AppContext.currency(), e.hourlyRate()) + "/hour x" + e.multiplier()
                    + "\nEstimated fee: " + Ui.money(AppContext.currency(), e.estimatedFee()));
                confirmButton.setDisable(false);
            });
    }
    @FXML private void confirmExit() {
        if (estimate == null) { statusLabel.setText("Search for the ticket first."); return; }
        confirmButton.setDisable(true);
        Ui.async(() -> ViewMapper.receipt(parkingService.exitVehicle(new ExitCommand(estimate.ticketNumber(), "",
                PaymentMethod.valueOf(paymentBox.getValue()), idempotencyKey))),
            statusLabel, r -> {
                receiptArea.setText(r.receiptText());
                detailsLabel.setText("Exit completed. Slot " + r.slotNumber() + " is available again.");
                statusLabel.setText("Payment successful.");
                estimate = null;
            });
        javafx.animation.PauseTransition p = new javafx.animation.PauseTransition(javafx.util.Duration.seconds(3));
        p.setOnFinished(e -> { if (estimate != null) confirmButton.setDisable(false); }); p.play();
    }
}
