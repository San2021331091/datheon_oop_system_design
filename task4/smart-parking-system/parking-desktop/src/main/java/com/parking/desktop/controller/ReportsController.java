package com.parking.desktop.controller;


import com.parking.application.service.ReportService;
import com.parking.desktop.config.AppContext;
import com.parking.desktop.model.ViewMapper;
import org.springframework.context.annotation.Scope;
import org.springframework.stereotype.Component;

import com.parking.desktop.model.Models.*;
import com.parking.desktop.util.Ui;
import javafx.fxml.FXML;
import javafx.scene.chart.BarChart;
import javafx.scene.chart.XYChart;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TextArea;
import javafx.stage.FileChooser;
import java.io.File;
import java.nio.file.Files;
@Component
@Scope("prototype")
public class ReportsController {
    private final ReportService reportService;
    public ReportsController(ReportService reportService) { this.reportService = reportService; }
    @FXML private ComboBox<String> periodBox;
    @FXML private BarChart<String, Number> revenueChart;
    @FXML private Label statusLabel, summaryLabel;
    @FXML private TextArea reportArea;
    private Revenue lastRevenue;
    @FXML public void initialize() {
        periodBox.getItems().setAll("DAILY", "WEEKLY", "MONTHLY");
        periodBox.setValue("WEEKLY");
        load();
    }
    @FXML private void load() {
        Ui.async(() -> ViewMapper.revenue(reportService.revenue(periodBox.getValue())), statusLabel, revenue -> {
            lastRevenue = revenue;
            summaryLabel.setText(periodBox.getValue() + " revenue: " + Ui.money(AppContext.currency(), revenue.totalRevenue())
                + " · " + revenue.completedTickets() + " completed ticket(s)");
            XYChart.Series<String, Number> series = new XYChart.Series<>(); series.setName("Revenue");
            for (DayRevenue d : revenue.days()) series.getData().add(new XYChart.Data<>(d.date().substring(5), d.revenue()));
            revenueChart.getData().setAll(series);
            Ui.async(() -> reportService.vehicleStats().stream().map(ViewMapper::toVehicleStat).toList(), statusLabel, stats -> {
                Ui.async(() -> ViewMapper.occupancy(reportService.occupancy()), statusLabel, occ -> {
                    StringBuilder sb = new StringBuilder();
                    sb.append("Vehicle statistics\n");
                    for (VehicleStat s : stats)
                        sb.append(Ui.pretty(s.vehicleType())).append(": active ").append(s.activeCount())
                          .append(", completed ").append(s.completedCount()).append(", revenue ")
                          .append(Ui.money(AppContext.currency(), s.revenue())).append("\n");
                    sb.append(String.format("\nOccupancy: %d of %d slots used (%.0f%% utilization), %d available, %d out of service\n",
                        occ.occupied(), occ.totalCapacity(), occ.utilizationPercent(), occ.available(), occ.outOfService()));
                    for (Floor f : occ.floors())
                        sb.append(String.format("Floor %d: %.0f%% occupied (%d/%d)\n",
                            f.floorNumber(), f.occupancyPercent(), f.occupiedSlots(), f.totalSlots()));
                    reportArea.setText(sb.toString());
                });
            });
        });
    }
    @FXML private void exportCsv() {
        if (lastRevenue == null) { statusLabel.setText("Load a report first."); return; }
        FileChooser chooser = new FileChooser();
        chooser.setInitialFileName("parking-revenue-report.csv");
        chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("CSV", "*.csv"));
        File file = chooser.showSaveDialog(reportArea.getScene().getWindow());
        if (file == null) return;
        StringBuilder csv = new StringBuilder("date,revenue,tickets\n");
        for (DayRevenue d : lastRevenue.days())
            csv.append(d.date()).append(',').append(d.revenue()).append(',').append(d.tickets()).append('\n');
        try { Files.writeString(file.toPath(), csv.toString()); statusLabel.setText("Report exported."); }
        catch (Exception e) { statusLabel.setText("Could not export the report."); }
    }
}
