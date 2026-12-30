package com.portfolio.order.ui;

import javafx.application.Application;
import javafx.fxml.FXMLLoader;
import javafx.scene.Scene;
import javafx.stage.Stage;

import org.springframework.boot.WebApplicationType;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;

import com.portfolio.order.OrderManagementApplication;

public class OrderDesktop extends Application {
    private static ConfigurableApplicationContext springContext;

    @Override
    public void start(Stage stage) throws Exception {
        FXMLLoader loader = new FXMLLoader(getClass().getResource("/fxml/orders.fxml"));
        loader.setControllerFactory(springContext::getBean);
        Scene scene = new Scene(loader.load(), 1100, 720);
        scene.getStylesheets().add(getClass().getResource("/css/orders.css").toExternalForm());
        stage.setTitle("Order Management Pipeline");
        stage.setMinWidth(760);
        stage.setMinHeight(600);
        stage.setScene(scene);
        stage.show();
    }

    public static void main(String[] args) {
        springContext = new SpringApplicationBuilder(OrderManagementApplication.class)
                .web(WebApplicationType.NONE)
                .headless(false)
                .run(args);
        try {
            launch(args);
        } finally {
            if (springContext.isActive()) {
                springContext.close();
            }
        }
    }

    @Override
    public void stop() {
        if (springContext != null && springContext.isActive()) {
            springContext.close();
        }
    }
}
