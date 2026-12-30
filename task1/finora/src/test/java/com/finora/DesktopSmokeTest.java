package com.finora;

import com.finora.domain.*;
import com.finora.service.AdminSession;
import com.finora.ui.controller.LoginController;
import com.finora.ui.navigation.*;
import javafx.application.Platform;
import javafx.fxml.FXMLLoader;
import javafx.scene.*;
import javafx.scene.control.*;
import javafx.scene.image.*;
import javafx.stage.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.List;
import java.util.concurrent.*;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE, properties = "finora.seed-demo=true")
@EnabledIfSystemProperty(named = "finora.uiTest", matches = "true")
@EnabledIf("databaseAvailable")
class DesktopSmokeTest extends DatabaseTestSupport {
    @Autowired ApplicationContext context;
    @Autowired Workspace workspace;
    @Autowired AdminSession session;
    private final java.util.concurrent.atomic.AtomicBoolean authenticated =
            new java.util.concurrent.atomic.AtomicBoolean();
    private Scene scene;
    private Stage stage;
    private final List<Throwable> failures = new CopyOnWriteArrayList<>();

    @Test void navigateAndPost() throws Exception {
        Platform.startup(() -> {
            Thread.currentThread().setUncaughtExceptionHandler((thread, error) -> failures.add(error));
            Platform.setImplicitExit(false);
        });
        try {
            // First launch on a fresh database: create the admin, then log in.
            fx(() -> {
                var loader = new FXMLLoader(getClass().getResource("/fxml/login.fxml"));
                loader.setControllerFactory(context::getBean);
                scene = new Scene(loader.load(), 1390, 790);
                scene.getStylesheets().add(getClass().getResource("/css/finora.css").toExternalForm());
                LoginController login = loader.getController();
                login.setOnAuthenticated(() -> authenticated.set(true));
                stage = new Stage();
                stage.setScene(scene);
                stage.setX(-3000);
                stage.show();
                return null;
            });
            awaitLoginMode(true);
            // Passwords are always masked: no show-password toggle anywhere.
            assertNull(node("showPassword"));
            assertTrue(node("password") instanceof PasswordField);
            // Custom Finora logo loads from the classpath at icon sizes.
            for (int size : new int[]{16, 32, 48, 64, 128, 256}) {
                var icon = new Image(getClass().getResourceAsStream("/images/logo-" + size + ".png"));
                assertFalse(icon.isError(), "logo-" + size + " failed to load");
                assertEquals(size, (int) icon.getWidth());
            }
            snapshot("login-setup");
            fx(() -> {
                ((TextField) node("username")).setText("smoke-admin");
                ((PasswordField) node("password")).setText("Smoke-Pass9!");
                ((PasswordField) node("confirm")).setText("Smoke-Pass9!");
                return null;
            });
            fx(() -> { ((Button) node("submit")).fire(); return null; });
            awaitLoginMode(false);
            snapshot("login");
            // Wrong password is rejected with the generic message.
            fx(() -> {
                ((PasswordField) node("password")).setText("not-the-password");
                ((Button) node("submit")).fire();
                return null;
            });
            awaitMessage("Invalid username or password.");
            // Forgot password: set a new password directly from the login screen.
            assertTrue(fx(() -> node("forgotLink").isVisible()));
            fx(() -> { ((Hyperlink) node("forgotLink")).fire(); return null; });
            assertEquals("Forgot Password", fx(() -> ((Label) node("title")).getText()));
            assertTrue(fx(() -> node("confirm") instanceof PasswordField));
            assertTrue(fx(() -> node("submit").isDisabled()),
                    "forgot submit must stay disabled until the policy passes");
            fx(() -> {
                ((PasswordField) node("password")).setText("Smoke-New9!");
                ((PasswordField) node("confirm")).setText("Smoke-New9!");
                return null;
            });
            assertTrue(fx(() -> !node("submit").isDisabled()));
            snapshot("login-forgot");
            confirm("submit");
            awaitMessage("Password updated. Log in with your new password.");
            assertEquals("Admin Login", fx(() -> ((Label) node("title")).getText()));
            assertEquals("smoke-admin", fx(() -> ((TextField) node("username")).getText()));
            fx(() -> {
                ((PasswordField) node("password")).setText("Smoke-New9!");
                ((Button) node("submit")).fire();
                return null;
            });
            for (int i = 0; i < 200 && !authenticated.get(); i++) Thread.sleep(50);
            assertTrue(authenticated.get(), "login did not complete");
            assertEquals("smoke-admin", session.currentUsername());
            fx(() -> {
                var loader = new FXMLLoader(getClass().getResource("/fxml/shell.fxml"));
                loader.setControllerFactory(context::getBean);
                scene.setRoot(loader.load());
                return null;
            });
            idle();
            assertEquals("smoke-admin", fx(() -> ((Label) node("profileName")).getText()));
            snapshot("dashboard-wide");
            fx(() -> {
                assertEquals(5, ((TableView<?>) node("recent")).getItems().size());
                stage.setWidth(1100);
                stage.setHeight(690);
                return null;
            });
            // My Accounts rows must not clip their title text at minimum size.
            assertTrue(fx(() -> ((javafx.scene.layout.VBox) node("rows")).getChildren().stream()
                    .allMatch(row -> row.getLayoutBounds().getHeight() >= 63)),
                    "account row clipped below 64px");
            fx(() -> { ((ScrollPane) node("contentScroll")).setVvalue(1.0); return null; });
            idle();
            snapshot("compact-accounts");
            fx(() -> { ((ScrollPane) node("contentScroll")).setVvalue(0); return null; });
            snapshot("compact");
            fx(() -> { stage.setWidth(1280); stage.setHeight(720); return null; });
            idle();
            fx(() -> { ((ScrollPane) node("contentScroll")).setVvalue(1.0); return null; });
            idle();
            snapshot("dashboard-1280-accounts");
            fx(() -> { ((ScrollPane) node("contentScroll")).setVvalue(0); return null; });
            fx(() -> { stage.setWidth(1100); stage.setHeight(690); return null; });
            idle();
            fx(() -> { ((ComboBox<?>) node("period")).getSelectionModel().select(2); return null; });
            idle();
            assertEquals(12, fx(() -> ((javafx.scene.chart.AreaChart<?, ?>) node("chart"))
                    .getData().getFirst().getData().size()));
            for (Page page : Page.values()) {
                click("go-" + page.name());
                assertEquals(page, fx(() -> workspace.page().get()));
                snapshot(page.name().toLowerCase());
            }
            click("go-ACCOUNTS");
            click("newAccount");
            fx(() -> { ((TextField) node("holder")).setText("Sample Holder"); return null; });
            click("saveAccount");
            Account selected = fx(() -> (Account) ((TableView<?>) node("accounts")).getSelectionModel().getSelectedItem());
            assertEquals("Sample Holder", selected.getAccountHolderName());
            fx(() -> { workspace.transact(selected.getId(), TransactionType.DEPOSIT); return null; });
            idle();
            fx(() -> { ((TextField) node("amount")).setText("1200"); return null; });
            confirm("submit");
            assertEquals("৳ 1,200.00", fx(() -> ((Label) node("balance")).getText()));
            fx(() -> {
                ((ComboBox<?>) node("type")).getSelectionModel().select(1);
                ((TextField) node("amount")).setText("100");
                return null;
            });
            confirm("submit");
            assertEquals("৳ 1,100.00", fx(() -> ((Label) node("balance")).getText()));
            click("history");
            assertEquals(2, fx(() -> ((TableView<?>) node("ledger")).getItems().size()));
            fx(() -> { ((ComboBox<?>) node("type")).getSelectionModel().select(1); return null; });
            click("apply");
            assertEquals(1, fx(() -> ((TableView<?>) node("ledger")).getItems().size()));
            click("reset");
            click("next");
            assertTrue(fx(() -> !node("previous").isDisabled()));
            click("go-MONTHLY");
            click("preview");
            confirm("process");
            assertEquals(1, fx(() -> ((TableView<?>) node("entries")).getItems().size()));
            // Admin management: add a second admin from Settings.
            click("go-SETTINGS");
            // Main content scrolls instead of clipping at minimum window size.
            assertTrue(node("contentScroll") instanceof ScrollPane);
            assertTrue(node("navScroll") instanceof ScrollPane);
            // fitToHeight squeezed pages into the viewport and killed
            // scrolling; it must stay off on shell and login alike.
            assertFalse(fx(() -> ((ScrollPane) node("contentScroll")).isFitToHeight()));
            assertTrue(fx(() -> ((ScrollPane) node("contentScroll")).isFitToWidth()));
            assertEquals(1, fx(() -> ((TableView<?>) node("admins")).getItems().size()));
            fx(() -> {
                ((TextField) node("newAdminUsername")).setText("second-admin");
                ((PasswordField) node("newAdminPassword")).setText("River-Admin9!");
                ((PasswordField) node("newAdminConfirm")).setText("River-Admin9!");
                return null;
            });
            click("addAdminButton");
            assertEquals(2, fx(() -> ((TableView<?>) node("admins")).getItems().size()));
            snapshot("settings-admins");
            // Scroll to the bottom of Settings at minimum size: Admin Users
            // panel must be reachable, not clipped.
            fx(() -> { ((ScrollPane) node("contentScroll")).setVvalue(1.0); return null; });
            idle();
            snapshot("settings-scrolled");
            // Pay & Transfer at the minimum window size: the page must be
            // taller than the viewport and scroll to the bottom, with both
            // panels reachable instead of squeezed/clipped.
            fx(() -> { stage.setWidth(920); stage.setHeight(600); return null; });
            click("go-PAYMENTS");
            idle();
            assertTrue(fx(() -> {
                ScrollPane scroll = (ScrollPane) node("contentScroll");
                return scroll.getContent().getLayoutBounds().getHeight()
                        > scroll.getViewportBounds().getHeight();
            }), "Pay & Transfer page is not taller than the viewport at 920x600");
            fx(() -> { ((ScrollPane) node("contentScroll")).setVvalue(1.0); return null; });
            idle();
            assertEquals(1.0, fx(() -> ((ScrollPane) node("contentScroll")).getVvalue()), 0.001);
            snapshot("pay-transfer-920-scrolled");
            fx(() -> { ((ScrollPane) node("contentScroll")).setVvalue(0); return null; });
            snapshot("pay-transfer-920");
            // Cards at a common laptop size; action buttons follow card status.
            fx(() -> { stage.setWidth(1280); stage.setHeight(720); return null; });
            click("go-PRODUCTS");
            // Every tab controller loads (queued, not dropped): all three
            // account pickers must have items and a selected value.
            for (String picker : new String[]{"cardAccount", "goalAccount", "loanAccount"}) {
                assertTrue(fx(() -> !((ComboBox<?>) node(picker)).getItems().isEmpty()),
                        picker + " picker is empty");
                assertTrue(fx(() -> ((ComboBox<?>) node(picker)).getValue() != null),
                        picker + " picker has no selection");
            }
            snapshot("cards-1280");
            String cardState = fx(() -> ((Label) node("cardSelectedLabel")).getText());
            boolean freezeOff = fx(() -> node("freezeCard").isDisabled());
            boolean unfreezeOff = fx(() -> node("unfreezeCard").isDisabled());
            boolean blockOff = fx(() -> node("blockCard").isDisabled());
            if (cardState.contains("Blocked")) {
                assertTrue(freezeOff && unfreezeOff && blockOff, "blocked card actions must be disabled");
                assertTrue(fx(() -> !node("unblockCard").isDisabled()), "unblock must be enabled for blocked card");
                assertTrue(fx(() -> node("blockedNote").isVisible()));
            } else if (cardState.contains("Frozen")) {
                assertTrue(freezeOff && !unfreezeOff && !blockOff, "frozen card actions");
            } else if (cardState.contains("Inactive")) {
                assertTrue(fx(() -> !node("activateCard").isDisabled()) && freezeOff && unfreezeOff && !blockOff,
                        "inactive card actions");
                assertTrue(fx(() -> node("inactiveNote").isVisible()));
            } else if (cardState.contains("Active")) {
                assertTrue(!freezeOff && unfreezeOff && !blockOff, "active card actions");
            }
            // Block the seeded card, issue a new one: the NEW card must be
            // selected and show Inactive, not the old Blocked card.
            confirm("blockCard");
            assertTrue(fx(() -> ((Label) node("cardSelectedLabel")).getText().contains("Blocked")));
            confirm("issueCard");
            String newCardState = fx(() -> ((Label) node("cardSelectedLabel")).getText());
            assertTrue(newCardState.contains("Inactive"),
                    "newly issued card should be selected as Inactive, was: " + newCardState);
            assertTrue(fx(() -> !node("activateCard").isDisabled()));
            snapshot("cards-new-inactive");
            confirm("activateCard");
            assertTrue(fx(() -> ((Label) node("cardSelectedLabel")).getText().contains("Active")));
            click("logout");
            assertNull(session.currentUsername());
            if (!failures.isEmpty()) throw new AssertionError(failures.getFirst());
        } finally {
            fx(() -> { if (stage != null) stage.close(); return null; });
            Platform.exit();
        }
    }

    private Node node(String id) { return scene.lookup("#" + id); }

    private void awaitLoginMode(boolean setup) throws Exception {
        String expected = setup ? "Create Admin Account" : "Admin Login";
        for (int i = 0; i < 600; i++) {
            Thread.sleep(50);
            if (!failures.isEmpty()) throw new AssertionError(failures.getFirst());
            String title = fx(() -> ((Label) node("title")).getText());
            // Setup submit stays disabled until the password policy passes.
            boolean submitReady = setup || fx(() -> !node("submit").isDisabled());
            if (expected.equals(title) && submitReady) return;
        }
        fail("login screen did not reach mode: " + expected + " (actual title: "
                + fx(() -> ((Label) node("title")).getText()) + ", message: "
                + fx(() -> ((Label) node("message")).getText()) + ")");
    }

    private void awaitMessage(String expected) throws Exception {
        for (int i = 0; i < 600; i++) {
            Thread.sleep(50);
            if (!failures.isEmpty()) throw new AssertionError(failures.getFirst());
            String text = fx(() -> ((Label) node("message")).getText());
            if (expected.equals(text)) return;
        }
        fail("expected login message: " + expected);
    }

    private void confirm(String id) throws Exception {
        fx(() -> {
            Platform.runLater(() -> {
                for (Window window : List.copyOf(Window.getWindows())) {
                    if (window.getScene().getRoot() instanceof DialogPane dialog) {
                        ((Button) dialog.lookupButton(dialog.getButtonTypes().getFirst())).fire();
                        return;
                    }
                }
            });
            ((Button) node(id)).fire();
            return null;
        });
        idle();
    }

    private void click(String id) throws Exception {
        fx(() -> { ((Button) node(id)).fire(); return null; });
        idle();
    }

    private void idle() throws Exception {
        for (int i = 0; i < 600; i++) {
            Thread.sleep(50);
            if (!failures.isEmpty()) throw new AssertionError(failures.getFirst());
            if (!fx(() -> workspace.busy().get())) return;
        }
        fail("UI did not finish loading");
    }

    private <T> T fx(Callable<T> operation) throws Exception {
        FutureTask<T> task = new FutureTask<>(operation);
        Platform.runLater(task);
        return task.get(15, TimeUnit.SECONDS);
    }

    private void snapshot(String name) throws Exception {
        Thread.sleep(180);
        WritableImage image = fx(() -> scene.snapshot(null));
        int w = (int) image.getWidth(), h = (int) image.getHeight();
        BufferedImage frame = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        int[] pixels = new int[w * h];
        image.getPixelReader().getPixels(0, 0, w, h, PixelFormat.getIntArgbInstance(), pixels, 0, w);
        frame.setRGB(0, 0, w, h, pixels, 0, w);
        ImageIO.write(frame, "png", new File("target/ui-" + name + ".png"));
    }
}
