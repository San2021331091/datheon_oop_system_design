package com.finora.ui;

import com.finora.FinoraApplication;
import com.finora.config.StartupFailureClassifier;
import com.finora.service.AdminSession;
import com.finora.service.MonthlyProcessingService;
import com.finora.ui.controller.LoginController;
import com.finora.ui.navigation.Page;
import com.finora.ui.navigation.Workspace;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.image.Image;
import javafx.stage.Screen;
import javafx.scene.control.Alert;
import javafx.stage.Stage;
import javafx.css.PseudoClass;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;

import java.io.IOException;

public class FinoraDesktop extends Application {
    private static final PseudoClass COMPACT = PseudoClass.getPseudoClass("compact");
    private static final PseudoClass NARROW = PseudoClass.getPseudoClass("narrow");
    private static final PseudoClass SHORT = PseudoClass.getPseudoClass("short");
    private ConfigurableApplicationContext context;
    private String startupMessage;
    private Stage stage;
    private Scene scene;

    @Override public void init() {
        try {
            context = new SpringApplicationBuilder(FinoraApplication.class)
                    .web(WebApplicationType.NONE).headless(false)
                    .run(getParameters().getRaw().toArray(String[]::new));
        } catch (RuntimeException startupFailure) {
            // Show the real cause category (config/auth/connection/SSL/migration);
            // never show connection strings or credentials.
            context = null;
            var classified = StartupFailureClassifier.classify(startupFailure);
            startupMessage = classified.userMessage();
            System.err.println(classified.logLine());
            System.err.println(StartupFailureClassifier.safeCauseChain(startupFailure));
        }
    }

    @Override public void start(Stage stage) throws Exception {
        this.stage = stage;
        installStageIcons(stage);
        if (context == null) {
            Alert error = new Alert(Alert.AlertType.ERROR, startupMessage != null ? startupMessage
                    : "Please try again. If it keeps happening, check the app "
                            + "configuration file (see the README).");
            error.setHeaderText("Finora could not start");
            error.showAndWait();
            Platform.exit();
            return;
        }
        stage.setTitle("Finora - Core Banking System");
        var screen = Screen.getPrimary().getVisualBounds();
        double availableWidth = Math.max(320, screen.getWidth() - 24);
        double availableHeight = Math.max(320, screen.getHeight() - 48);
        stage.setMinWidth(Math.min(920, availableWidth));
        stage.setMinHeight(Math.min(600, availableHeight));
        stage.setWidth(Math.min(1420, availableWidth));
        stage.setHeight(Math.min(826, availableHeight));
        stage.centerOnScreen();
        // Logout returns to the login screen; the session is memory-only.
        context.getBean(AdminSession.class).setLogoutHandler(() -> {
            try {
                showLogin();
            } catch (IOException ex) {
                throw new IllegalStateException("Could not load the login screen", ex);
            }
        });
        showLogin();
        stage.show();
    }

    /** First launch shows "Create admin account"; afterwards, admin login. */
    private void showLogin() throws IOException {
        FXMLLoader loader = new FXMLLoader(getClass().getResource("/fxml/login.fxml"));
        loader.setControllerFactory(context::getBean);
        Parent root = loader.load();
        LoginController controller = loader.getController();
        controller.setOnAuthenticated(() -> {
            try {
                showShell();
            } catch (IOException ex) {
                throw new IllegalStateException("Could not load the main window", ex);
            }
        });
        setRoot(root);
    }

    private void showShell() throws IOException {
        FXMLLoader loader = new FXMLLoader(getClass().getResource("/fxml/shell.fxml"));
        loader.setControllerFactory(context::getBean);
        Parent root = loader.load();
        setRoot(root);
        postDueMonthlyInterest();
    }

    /**
     * After every successful login, post interest/fees for any completed
     * months that were missed while the app was closed. Runs in the
     * background through the workspace queue; silent when nothing is due.
     */
    private void postDueMonthlyInterest() {
        Workspace workspace = context.getBean(Workspace.class);
        MonthlyProcessingService monthly = context.getBean(MonthlyProcessingService.class);
        workspace.load(monthly::processDueMonths, result -> {
            if (result.posted()) {
                workspace.show(Page.DASHBOARD);
                workspace.success(result.summary());
            } else if (result.failedAccounts() > 0) {
                workspace.error("Monthly interest could not be posted for "
                        + result.failedAccounts()
                        + (result.failedAccounts() == 1 ? " account" : " accounts")
                        + ". It will be retried next time you sign in.");
            }
        });
    }

    /**
     * Finora logo at every size Windows may ask for (title bar, taskbar,
     * Alt-Tab), set before the stage is shown so the default JavaFX icon
     * never appears.
     */
    private void installStageIcons(Stage stage) {
        for (int size : new int[]{16, 32, 48, 64, 128, 256}) {
            var stream = getClass().getResourceAsStream("/images/logo-" + size + ".png");
            if (stream != null) {
                stage.getIcons().add(new Image(stream));
            }
        }
    }

    private void setRoot(Parent root) {
        if (scene == null) {
            scene = new Scene(root, Math.max(1, stage.getWidth()), Math.max(1, stage.getHeight()));
            scene.getStylesheets().add(getClass().getResource("/css/finora.css").toExternalForm());
            scene.widthProperty().addListener((obs, old, width) -> updateResponsiveState());
            scene.heightProperty().addListener((obs, old, height) -> updateResponsiveState());
            stage.setScene(scene);
        } else {
            scene.setRoot(root);
        }
        updateResponsiveState();
    }

    private void updateResponsiveState() {
        if (scene == null) return;
        Parent root = scene.getRoot();
        double width = scene.getWidth();
        double height = scene.getHeight();
        root.pseudoClassStateChanged(COMPACT, width > 0 && width < 1180);
        root.pseudoClassStateChanged(NARROW, width > 0 && width < 960);
        root.pseudoClassStateChanged(SHORT, height > 0 && height < 760);
    }

    @Override public void stop() {
        if (context != null) context.close();
    }
}
