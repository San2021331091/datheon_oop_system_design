package com.parking.desktop.controller;


import com.parking.application.service.ParkingFloorService;
import com.parking.application.service.TicketService;
import com.parking.desktop.config.AppContext;
import com.parking.desktop.model.ViewMapper;
import org.springframework.context.annotation.Scope;
import org.springframework.stereotype.Component;

import com.parking.desktop.model.Models.*;
import com.parking.desktop.util.Photos;
import com.parking.desktop.util.Ui;
import javafx.scene.image.ImageView;
import javafx.scene.layout.StackPane;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.scene.chart.BarChart;
import javafx.scene.chart.CategoryAxis;
import javafx.scene.chart.NumberAxis;
import javafx.scene.chart.XYChart;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
@Component
@Scope("prototype")
public class DashboardController {
    private final ParkingFloorService floorService;
    private final TicketService ticketService;
    public DashboardController(ParkingFloorService floorService, TicketService ticketService) {
        this.floorService = floorService; this.ticketService = ticketService;
    }
    @FXML private Label capacityLabel, availableLabel, occupiedLabel, oosLabel, revenueLabel, activeLabel, statusLabel, bannerTitle;
    @FXML private BarChart<String, Number> floorChart, revenueChart;
    @FXML private TableView<Ticket> recentTable;
    @FXML private StackPane bannerPane;
    @FXML private ImageView bannerImage;
    @FXML public void initialize() {
        bannerImage.setImage(Photos.load("/images/dashboard-banner.jpg"));
        Photos.coverBanner(bannerImage, bannerPane, 190);
        TableColumn<Ticket, String> ticket = col("Ticket", t -> t.ticketNumber());
        TableColumn<Ticket, String> reg = col("Registration", t -> t.registrationNumber());
        TableColumn<Ticket, String> type = col("Vehicle", t -> Ui.pretty(t.vehicleType()));
        TableColumn<Ticket, String> slot = col("Slot", t -> "F" + t.floorNumber() + " " + t.slotNumber());
        TableColumn<Ticket, String> status = col("Status", t -> Ui.pretty(t.status()));
        TableColumn<Ticket, String> amount = col("Amount", t -> t.totalAmount() == null ? "-" : Ui.money(AppContext.currency(), t.totalAmount()));
        recentTable.getColumns().setAll(ticket, reg, type, slot, status, amount);
        recentTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        load();
    }
    private TableColumn<Ticket, String> col(String title, java.util.function.Function<Ticket, String> fn) {
        TableColumn<Ticket, String> c = new TableColumn<>(title);
        c.setCellValueFactory(v -> new SimpleStringProperty(fn.apply(v.getValue())));
        return c;
    }
    @FXML private void load() {
        Ui.async(() -> ViewMapper.overview(floorService.overview(ticketService)), statusLabel, o -> {
            AppContext.setCurrency(o.currency());
            bannerTitle.setText(o.lotName());
            capacityLabel.setText(String.valueOf(o.totalCapacity()));
            availableLabel.setText(String.valueOf(o.availableSlots()));
            occupiedLabel.setText(String.valueOf(o.occupiedSlots()));
            oosLabel.setText(String.valueOf(o.outOfServiceSlots()));
            revenueLabel.setText(Ui.money(o.currency(), o.todayRevenue()));
            activeLabel.setText(String.valueOf(o.activeTickets()));
            XYChart.Series<String, Number> occ = new XYChart.Series<>(); occ.setName("Occupied");
            XYChart.Series<String, Number> avail = new XYChart.Series<>(); avail.setName("Available");
            for (Floor f : o.floors()) {
                occ.getData().add(new XYChart.Data<>("Floor " + f.floorNumber(), f.occupiedSlots()));
                avail.getData().add(new XYChart.Data<>("Floor " + f.floorNumber(), f.availableSlots()));
            }
            floorChart.getData().setAll(occ, avail);
            XYChart.Series<String, Number> rev = new XYChart.Series<>(); rev.setName("Revenue");
            for (DayRevenue d : o.weeklyRevenue()) rev.getData().add(new XYChart.Data<>(d.date().substring(5), d.revenue()));
            revenueChart.getData().setAll(rev);
            recentTable.setItems(FXCollections.observableArrayList(o.recentTickets()));
        });
    }
    @FXML private void quickEntry() { AppContext.navigate("vehicle-entry"); }
    @FXML private void quickExit() { AppContext.navigate("vehicle-exit"); }
}
