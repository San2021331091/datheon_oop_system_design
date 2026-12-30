package com.parking.desktop;


import javafx.application.Application;
import javafx.application.Platform;
import javafx.fxml.FXMLLoader;
import javafx.geometry.Rectangle2D;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.scene.image.Image;
import javafx.stage.Screen;
import javafx.stage.Stage;
import javafx.stage.StageStyle;
import com.parking.desktop.config.ParkingDesktopConfig;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;
import java.util.Objects;

/**
 * Desktop entry point. The application services run in this same process with
 * no web server and no port: screens call the services directly, the same way
 * the Finora banking app (Task 1) is wired.
 */
public class SmartParkingApplication extends Application {
    private ConfigurableApplicationContext context;

    @Override public void init() {
        try {
            context = new SpringApplicationBuilder(ParkingDesktopConfig.class)
                .web(WebApplicationType.NONE).headless(false).run();
        } catch (Exception e) {
            Platform.runLater(() -> {
                Alert alert = new Alert(Alert.AlertType.ERROR,
                    "Smart Parking could not start. Check your internet connection and database configuration, then try again.");
                alert.setHeaderText("Smart Parking"); alert.showAndWait(); Platform.exit();
            });
            throw new IllegalStateException(e);
        }
    }

    @Override public void start(Stage stage) throws Exception {
        FXMLLoader loader = new FXMLLoader(
            Objects.requireNonNull(getClass().getResource("/fxml/shell.fxml")));
        loader.setControllerFactory(context::getBean);
        Parent root = loader.load();
        // Normal decorated Windows window (minimize/maximize/close), sized to fit the
        // visible screen area so the title bar can never land off-screen on scaled displays.
        stage.initStyle(StageStyle.DECORATED);
        Rectangle2D bounds = Screen.getPrimary().getVisualBounds();
        double width = Math.min(1280, bounds.getWidth() * 0.88);
        double height = Math.min(800, bounds.getHeight() * 0.88);
        Scene scene = new Scene(root, width, height);
        scene.getStylesheets().add(Objects.requireNonNull(getClass().getResource("/css/main.css")).toExternalForm());
        stage.setTitle("Smart Parking Lot Management System");
        for (int size : new int[]{16, 32, 48, 64, 128, 256}) {
            var stream = getClass().getResourceAsStream("/images/logo-" + size + ".png");
            if (stream != null) stage.getIcons().add(new Image(stream));
        }
        stage.setMinWidth(Math.min(920, bounds.getWidth()));
        stage.setMinHeight(Math.min(600, bounds.getHeight()));
        stage.setResizable(true);
        stage.setScene(scene);
        stage.setX(bounds.getMinX() + (bounds.getWidth() - width) / 2);
        stage.setY(bounds.getMinY() + (bounds.getHeight() - height) / 2);
        stage.show();
    }

    @Override public void stop() {
        if (context != null) context.close();
    }

    public static void main(String[] args) { launch(args); }
}
