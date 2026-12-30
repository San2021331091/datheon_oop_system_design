package com.finora.ui.controller;

import com.finora.domain.*;
import com.finora.service.ReportService;
import com.finora.ui.navigation.Workspace;
import javafx.fxml.FXML;
import javafx.scene.chart.*;
import javafx.scene.control.*;
import javafx.scene.layout.HBox;
import org.springframework.context.annotation.Scope;
import org.springframework.stereotype.Component;
import java.math.BigDecimal;

import static com.finora.domain.TransactionType.*;
import static com.finora.ui.controller.Views.*;
import static org.kordamp.ikonli.bootstrapicons.BootstrapIcons.*;

@Component @Scope("prototype")
public class ReportsController {
    @FXML private HBox metrics;
    @FXML private TableView<Account> table;
    @FXML private TableView<java.util.Map.Entry<String, BigDecimal>> categories;
    @FXML private Label balance;
    @FXML private BarChart<String, Number> chart;
    private final ReportService reports;
    private final Workspace workspace;

    public ReportsController(ReportService reports, Workspace workspace) {
        this.reports = reports;
        this.workspace = workspace;
    }

    @FXML private void initialize() {
        setup(table, "No accounts yet");
        column(table, "Account", 150, Account::getAccountNumber);
        column(table, "Type", 110, Account::type);
        monetary(table, "Balance (৳)", 145, Account::getBalance, false);
        setup(categories, "No categorised spending yet. Pay a bill or make a transfer.");
        column(categories, "Category", 320, java.util.Map.Entry::getKey);
        monetary(categories, "Total spent (৳)", 220, java.util.Map.Entry::getValue, false);
        DashboardController.compactAxis((NumberAxis) chart.getYAxis());
        workspace.load(() -> reports.summary(6), report -> {
            var totals = report.totals();
            metric(metrics, "Total Deposits", totals.get(DEPOSIT), ARROW_DOWN_CIRCLE_FILL, "green");
            metric(metrics, "Total Withdrawals", totals.get(WITHDRAWAL), ARROW_UP_CIRCLE_FILL, "orange");
            metric(metrics, "Interest Earned", totals.get(INTEREST), PERCENT, "purple");
            metric(metrics, "Fees Charged", totals.get(FEE), RECEIPT, "blue");
            table.getItems().setAll(report.accounts());
            categories.getItems().setAll(report.categorySpending().entrySet());
            balance.setText(money(report.balance()));
            var series = new XYChart.Series<String, Number>();
            java.util.List.of(DEPOSIT, WITHDRAWAL, INTEREST, FEE,
                            com.finora.domain.TransactionType.TRANSFER_OUT,
                            com.finora.domain.TransactionType.BILL_PAYMENT)
                    .forEach(type -> series.getData().add(new XYChart.Data<>(type.toString(), totals.get(type))));
            chart.getData().add(series);
            for (var point : series.getData()) {
                Tooltip.install(point.getNode(), new Tooltip(money((BigDecimal) point.getYValue())));
            }
        });
    }
}
