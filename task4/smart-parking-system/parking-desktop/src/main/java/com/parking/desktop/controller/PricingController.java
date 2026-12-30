package com.parking.desktop.controller;


import com.parking.application.dto.Dtos.PricingView;
import com.parking.application.service.PricingService;
import com.parking.desktop.model.ViewMapper;
import com.parking.domain.enums.VehicleType;
import com.parking.domain.strategy.PricingPolicy;
import org.springframework.context.annotation.Scope;
import org.springframework.stereotype.Component;

import com.parking.desktop.model.Models.Pricing;
import com.parking.desktop.util.Ui;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import javafx.scene.layout.GridPane;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
@Component
@Scope("prototype")
public class PricingController {
    private final PricingService pricingService;
    public PricingController(PricingService pricingService) { this.pricingService = pricingService; }
    @FXML private GridPane pricingGrid;
    @FXML private Label statusLabel;
    private final List<TextField[]> fields = new ArrayList<>();
    private final List<CheckBox> actives = new ArrayList<>();
    private List<Pricing> rules = List.of();
    @FXML public void initialize() { load(); }
    @FXML private void load() {
        Ui.async(() -> pricingService.allPolicies().stream()
                .map(p -> ViewMapper.pricing(new PricingView(p.vehicleType(), p.hourlyRate(),
                    p.peakMultiplier(), p.weekendMultiplier(), p.active()))).toList(), statusLabel, result -> {
            rules = result; fields.clear(); actives.clear(); pricingGrid.getChildren().clear();
            String[] headers = {"Vehicle", "Hourly rate", "Peak x", "Weekend x", "Active"};
            for (int c = 0; c < headers.length; c++) {
                Label h = new Label(headers[c]); h.getStyleClass().add("table-header-label");
                pricingGrid.add(h, c, 0);
            }
            int row = 1;
            for (Pricing p : result) {
                pricingGrid.add(new Label(Ui.pretty(p.vehicleType())), 0, row);
                TextField rate = field(p.hourlyRate()), peak = field(p.peakMultiplier()), weekend = field(p.weekendMultiplier());
                pricingGrid.add(rate, 1, row); pricingGrid.add(peak, 2, row); pricingGrid.add(weekend, 3, row);
                CheckBox active = new CheckBox(); active.setSelected(p.active());
                pricingGrid.add(active, 4, row);
                fields.add(new TextField[]{rate, peak, weekend}); actives.add(active);
                row++;
            }
        });
    }
    private TextField field(BigDecimal v) { TextField f = new TextField(v.toPlainString()); f.setPrefWidth(105); f.setMinWidth(60); f.setMaxWidth(Double.MAX_VALUE); return f; }
    @FXML private void save() {
        try {
            List<Pricing> updated = new ArrayList<>();
            for (int i = 0; i < rules.size(); i++) {
                updated.add(new Pricing(rules.get(i).vehicleType(),
                    new BigDecimal(fields.get(i)[0].getText().trim()),
                    new BigDecimal(fields.get(i)[1].getText().trim()),
                    new BigDecimal(fields.get(i)[2].getText().trim()), actives.get(i).isSelected()));
            }
            statusLabel.setText("Saving...");
            Ui.async(() -> {
                for (Pricing p : updated)
                    pricingService.updatePolicy(new PricingPolicy(VehicleType.valueOf(p.vehicleType()),
                        p.hourlyRate(), p.peakMultiplier(), p.weekendMultiplier(), p.active()));
                return null;
            }, statusLabel, r -> { statusLabel.setText("Pricing saved."); load(); });
        } catch (NumberFormatException e) {
            statusLabel.setText("Rates and multipliers must be numbers.");
        }
    }
}
