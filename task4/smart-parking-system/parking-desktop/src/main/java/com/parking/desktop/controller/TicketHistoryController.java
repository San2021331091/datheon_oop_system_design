package com.parking.desktop.controller;


import com.parking.application.service.TicketService;
import com.parking.desktop.config.AppContext;
import com.parking.desktop.model.ViewMapper;
import com.parking.domain.enums.TicketStatus;
import com.parking.domain.enums.VehicleType;
import org.springframework.context.annotation.Scope;
import org.springframework.stereotype.Component;

import com.parking.desktop.model.Models.Ticket;
import com.parking.desktop.util.Ui;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.scene.control.*;
@Component
@Scope("prototype")
public class TicketHistoryController {
    private final TicketService ticketService;
    public TicketHistoryController(TicketService ticketService) { this.ticketService = ticketService; }
    @FXML private TextField searchField;
    @FXML private ComboBox<String> typeBox, statusBox;
    @FXML private TableView<Ticket> table;
    @FXML private Label statusLabel, pageLabel, detailsLabel;
    @FXML private Button prevButton, nextButton;
    private int page = 0; private long total = 0; private static final int SIZE = 15;
    @FXML public void initialize() {
        typeBox.getItems().setAll("All vehicles", "MOTORCYCLE", "COMPACT_CAR", "LARGE_SUV", "ELECTRIC_VEHICLE");
        typeBox.setValue("All vehicles");
        statusBox.getItems().setAll("All statuses", "ACTIVE", "COMPLETED", "CANCELLED");
        statusBox.setValue("All statuses");
        table.getColumns().setAll(
            col("Ticket", t -> t.ticketNumber()), col("Registration", t -> t.registrationNumber()),
            col("Vehicle", t -> Ui.pretty(t.vehicleType())), col("Slot", t -> "F" + t.floorNumber() + " " + t.slotNumber()),
            col("Entry", t -> Ui.time(t.entryTime())), col("Exit", t -> Ui.time(t.exitTime())),
            col("Duration", t -> t.durationMinutes() == null ? "-" : t.durationMinutes() + " min"),
            col("Amount", t -> t.totalAmount() == null ? "-" : Ui.money(AppContext.currency(), t.totalAmount())),
            col("Status", t -> Ui.pretty(t.status())));
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        table.getSelectionModel().selectedItemProperty().addListener((o, a, t) -> {
            if (t != null) detailsLabel.setText(t.ticketNumber() + " · " + t.registrationNumber() + " · "
                + Ui.pretty(t.vehicleType()) + " · Floor " + t.floorNumber() + " slot " + t.slotNumber()
                + " · " + Ui.pretty(t.status()));
        });
        load();
    }
    private TableColumn<Ticket, String> col(String title, java.util.function.Function<Ticket, String> fn) {
        TableColumn<Ticket, String> c = new TableColumn<>(title);
        c.setCellValueFactory(v -> new SimpleStringProperty(fn.apply(v.getValue()))); return c;
    }
    @FXML private void search() { page = 0; load(); }
    @FXML private void prev() { if (page > 0) { page--; load(); } }
    @FXML private void next() { if ((page + 1L) * SIZE < total) { page++; load(); } }
    private void load() {
        String type = "All vehicles".equals(typeBox.getValue()) ? null : typeBox.getValue();
        String status = "All statuses".equals(statusBox.getValue()) ? null : statusBox.getValue();
        Ui.async(() -> ViewMapper.ticketPage(ticketService.history(searchField.getText(),
                type == null ? null : VehicleType.valueOf(type),
                status == null ? null : TicketStatus.valueOf(status), page, SIZE)), statusLabel, result -> {
            total = result.total();
            table.setItems(FXCollections.observableArrayList(result.items()));
            pageLabel.setText("Page " + (page + 1) + " · " + total + " ticket(s)");
            prevButton.setDisable(page == 0);
            nextButton.setDisable((page + 1L) * SIZE >= total);
        });
    }
}
