package com.portfolio.order.ui;

import java.math.BigDecimal;

import javafx.application.Platform;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;

import org.springframework.stereotype.Component;

import com.portfolio.order.application.CreateOrderCommand;
import com.portfolio.order.application.OrderService;
import com.portfolio.order.domain.Order;
import com.portfolio.order.domain.OrderStatus;
import com.portfolio.order.domain.PaymentMethod;

@Component
public class OrderDashboardController {
    @FXML private BorderPane root;
    @FXML private HBox header;
    @FXML private VBox sidebar;
    @FXML private VBox content;
    @FXML private TextField emailField;
    @FXML private TextField amountField;
    @FXML private ComboBox<PaymentMethod> paymentMethodField;
    @FXML private ComboBox<OrderStatus> statusField;
    @FXML private TableView<OrderView> orderTable;
    @FXML private TableColumn<OrderView, String> idColumn;
    @FXML private TableColumn<OrderView, String> emailColumn;
    @FXML private TableColumn<OrderView, BigDecimal> amountColumn;
    @FXML private TableColumn<OrderView, String> paymentColumn;
    @FXML private TableColumn<OrderView, String> statusColumn;
    @FXML private Label statusLabel;

    private final OrderService orderService;

    public OrderDashboardController(OrderService orderService) {
        this.orderService = orderService;
    }

    @FXML
    private void initialize() {
        paymentMethodField.setItems(FXCollections.observableArrayList(PaymentMethod.values()));
        paymentMethodField.getSelectionModel().select(PaymentMethod.CREDIT_CARD);
        statusField.setItems(FXCollections.observableArrayList(OrderStatus.values()));

        idColumn.setCellValueFactory(cell ->
                new ReadOnlyStringWrapper(cell.getValue().getId().toString()));
        emailColumn.setCellValueFactory(cell ->
                new ReadOnlyStringWrapper(cell.getValue().getCustomerEmail()));
        amountColumn.setCellValueFactory(cell ->
                new ReadOnlyObjectWrapper<>(cell.getValue().getAmount()));
        paymentColumn.setCellValueFactory(cell ->
                new ReadOnlyStringWrapper(cell.getValue().getPaymentMethod().name()));
        statusColumn.setCellValueFactory(cell ->
                new ReadOnlyStringWrapper(cell.getValue().getStatus().name()));

        orderTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_ALL_COLUMNS);

        root.sceneProperty().addListener((observable, oldScene, scene) -> {
            if (scene != null) {
                scene.widthProperty().addListener((widthObservable, oldWidth, width) -> {
                    applyResponsiveLayout(width.doubleValue());
                });
                applyResponsiveLayout(scene.getWidth());
            }
        });

        orderTable.getSelectionModel().selectedItemProperty().addListener((observable, oldValue, order) -> {
            if (order != null) {
                statusField.getSelectionModel().select(order.getStatus());
            }
        });
        refreshOrders();
    }

    @FXML
    private void createOrder() {
        try {
            if (emailField.getText().isBlank()) {
                throw new IllegalArgumentException("Customer email is required");
            }
            BigDecimal amount = new BigDecimal(amountField.getText().trim());
            if (amount.signum() <= 0) {
                throw new IllegalArgumentException("Amount must be greater than zero");
            }
            PaymentMethod paymentMethod = paymentMethodField.getValue();
            String customerEmail = emailField.getText().trim();

            Thread.startVirtualThread(() -> {
                try {
                    orderService.createOrder(new CreateOrderCommand(customerEmail, amount, paymentMethod));
                    Platform.runLater(() -> {
                        emailField.clear();
                        amountField.clear();
                        setStatus("Order created", false);
                        refreshOrders();
                    });
                } catch (Exception exception) {
                    showError(exception);
                }
            });
        } catch (RuntimeException exception) {
            showError(exception);
        }
    }

    @FXML
    private void refreshOrders() {
        Thread.startVirtualThread(() -> {
            try {
                var orders = orderService.getOrders().stream().map(OrderView::from).toList();
                Platform.runLater(() -> {
                    orderTable.setItems(FXCollections.observableArrayList(orders));
                    setStatus(orders.size() + " order(s) loaded", false);
                });
            } catch (Exception exception) {
                showError(exception);
            }
        });
    }

    @FXML
    private void closeApplication() {
        Platform.exit();
    }

    @FXML
    private void updateSelectedStatus() {
        OrderView order = orderTable.getSelectionModel().getSelectedItem();
        OrderStatus status = statusField.getValue();
        if (order == null) {
            setStatus("Select an order first", true);
            return;
        }
        if (status == null) {
            setStatus("Select a status", true);
            return;
        }

        Thread.startVirtualThread(() -> {
            try {
                orderService.updateStatus(order.getId(), status);
                Platform.runLater(() -> {
                    setStatus("Order status updated", false);
                    refreshOrders();
                });
            } catch (Exception exception) {
                showError(exception);
            }
        });
    }

    private void showError(Exception exception) {
        Platform.runLater(() ->
                setStatus(exception.getMessage() == null ? "Unexpected error" : exception.getMessage(), true));
    }

    private void setStatus(String text, boolean error) {
        statusLabel.setText(text);
        statusLabel.getStyleClass().removeAll("success", "error");
        statusLabel.getStyleClass().add(error ? "error" : "success");
    }

    private void applyResponsiveLayout(double width) {
        if (width < 950) {
            sidebar.setPrefWidth(220);
            sidebar.setStyle("-fx-padding: 14;");
            content.setStyle("-fx-padding: 14;");
            header.setStyle("-fx-padding: 12 14 12 14;");
            idColumn.setVisible(width >= 760);
            amountColumn.setVisible(width >= 820);
        } else {
            sidebar.setPrefWidth(280);
            sidebar.setStyle("-fx-padding: 22;");
            content.setStyle("-fx-padding: 22;");
            header.setStyle("-fx-padding: 18 24 18 24;");
            idColumn.setVisible(true);
            amountColumn.setVisible(true);
        }
    }
}
