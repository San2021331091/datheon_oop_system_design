package com.parking.desktop.controller;


import com.parking.application.service.SettingsService;
import com.parking.desktop.config.AppContext;
import com.parking.desktop.model.ViewMapper;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.context.annotation.Scope;
import org.springframework.stereotype.Component;

import com.parking.desktop.util.Ui;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import java.util.HashMap;
import java.util.Map;
@Component
@Scope("prototype")
public class ShellController {
    private final ConfigurableApplicationContext context;
    private final SettingsService settingsService;
    public ShellController(ConfigurableApplicationContext context, SettingsService settingsService) {
        this.context = context; this.settingsService = settingsService;
    }
    @FXML private BorderPane root;
    @FXML private ScrollPane contentScroll;
    @FXML private VBox contentBox;
    @FXML private Label pageTitle, statusLabel, lotNameLabel;
    @FXML private Button navDashboard, navEntry, navExit, navFloors, navHistory, navPricing, navReports, navSettings;
    private final Map<String, Button> navButtons = new HashMap<>();
    private String current = "dashboard";

    @FXML public void initialize() {
        navButtons.put("dashboard", navDashboard); navButtons.put("vehicle-entry", navEntry);
        navButtons.put("vehicle-exit", navExit); navButtons.put("parking-floors", navFloors);
        navButtons.put("ticket-history", navHistory); navButtons.put("pricing-management", navPricing);
        navButtons.put("reports", navReports); navButtons.put("settings", navSettings);
        contentBox.minHeightProperty().bind(contentScroll.heightProperty().subtract(2));
        // fitToWidth only stretches content narrower than the viewport; it never
        // shrinks wider content, so bind widths to the viewport (which already
        // excludes the vertical scrollbar) to stop cards clipping at the right.
        contentBox.setMinWidth(0);
        contentBox.prefWidthProperty().bind(
            javafx.beans.binding.Bindings.createDoubleBinding(
                () -> contentScroll.getViewportBounds().getWidth(),
                contentScroll.viewportBoundsProperty()));
        contentBox.maxWidthProperty().bind(contentBox.prefWidthProperty());
        root.widthProperty().addListener((obs, oldW, newW) -> {
            boolean narrow = newW.doubleValue() < 1050;
            if (narrow && !root.getStyleClass().contains("narrow")) root.getStyleClass().add("narrow");
            if (!narrow) root.getStyleClass().remove("narrow");
        });
        contentScroll.setFitToWidth(true); contentScroll.setFitToHeight(false);
        AppContext.setNavigator(this::show);
        Ui.async(() -> ViewMapper.settings(settingsService.getSettings()), null, s -> {
            lotNameLabel.setText(s.lotName()); AppContext.setCurrency(s.currency());
            if ("dark".equalsIgnoreCase(s.theme())) root.getStyleClass().add("dark");
        });
        show("dashboard");
    }
    @FXML private void goDashboard() { show("dashboard"); }
    @FXML private void goEntry() { show("vehicle-entry"); }
    @FXML private void goExit() { show("vehicle-exit"); }
    @FXML private void goFloors() { show("parking-floors"); }
    @FXML private void goHistory() { show("ticket-history"); }
    @FXML private void goPricing() { show("pricing-management"); }
    @FXML private void goReports() { show("reports"); }
    @FXML private void goSettings() { show("settings"); }
    @FXML private void refresh() { show(current); }

    public void show(String page) {
        current = page;
        navButtons.forEach((key, btn) -> {
            btn.getStyleClass().remove("nav-active");
            if (key.equals(page)) btn.getStyleClass().add("nav-active");
        });
        pageTitle.setText(switch (page) {
            case "vehicle-entry" -> "Vehicle Entry"; case "vehicle-exit" -> "Vehicle Exit";
            case "parking-floors" -> "Parking Floors"; case "ticket-history" -> "Ticket History";
            case "pricing-management" -> "Pricing Management"; case "reports" -> "Reports";
            case "settings" -> "Settings"; default -> "Dashboard";
        });
        try {
            FXMLLoader loader = new FXMLLoader(getClass().getResource("/fxml/" + page + ".fxml"));
            loader.setControllerFactory(context::getBean);
            Node node = loader.load();
            if (node instanceof Region region) {
                region.setMinWidth(0);
                region.prefWidthProperty().bind(contentBox.widthProperty());
                region.maxWidthProperty().bind(contentBox.widthProperty());
            }
            contentBox.getChildren().setAll(node);
            contentScroll.setVvalue(0);
            statusLabel.setText("");
        } catch (Exception e) {
            statusLabel.setText("Could not open this screen.");
        }
    }
}
