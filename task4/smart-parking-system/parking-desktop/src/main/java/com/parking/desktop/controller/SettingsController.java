package com.parking.desktop.controller;


import com.parking.application.service.SettingsService;
import com.parking.desktop.config.AppContext;
import com.parking.desktop.model.ViewMapper;
import com.parking.domain.enums.AllocationStrategyType;
import org.springframework.context.annotation.Scope;
import org.springframework.stereotype.Component;

import com.parking.desktop.util.Ui;
import javafx.fxml.FXML;
import javafx.scene.control.*;
@Component
@Scope("prototype")
public class SettingsController {
    private final SettingsService settingsService;
    public SettingsController(SettingsService settingsService) { this.settingsService = settingsService; }
    @FXML private TextField lotNameField, addressField, currencyField;
    @FXML private ComboBox<String> strategyBox, themeBox;
    @FXML private Label statusLabel, capacityLabel;
    @FXML public void initialize() {
        strategyBox.getItems().setAll("NEAREST", "BEST_FIT", "LOAD_BALANCED");
        themeBox.getItems().setAll("light", "dark");
        load();
    }
    @FXML private void load() {
        Ui.async(() -> ViewMapper.settings(settingsService.getSettings()), statusLabel, s -> {
            lotNameField.setText(s.lotName()); addressField.setText(s.address() == null ? "" : s.address());
            currencyField.setText(s.currency()); strategyBox.setValue(s.allocationStrategy()); themeBox.setValue(s.theme());
            capacityLabel.setText(s.floorCount() + " floor(s), " + s.totalSlots() + " slot(s) configured.");
            AppContext.setCurrency(s.currency());
        });
    }
    @FXML private void save() {
        Ui.async(() -> ViewMapper.settings(settingsService.updateSettings(
                lotNameField.getText(), addressField.getText(), currencyField.getText(),
                strategyBox.getValue() == null ? null : AllocationStrategyType.valueOf(strategyBox.getValue()),
                themeBox.getValue())), statusLabel, s -> {
            AppContext.setCurrency(s.currency());
            statusLabel.setText("Settings saved. Theme applies on next start.");
            load();
        });
    }
}
