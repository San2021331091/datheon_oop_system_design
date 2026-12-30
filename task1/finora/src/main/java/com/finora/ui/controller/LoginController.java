package com.finora.ui.controller;

import com.finora.exception.BankingException;
import com.finora.service.AdminSession;
import com.finora.service.AuthService;
import javafx.concurrent.Task;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import org.springframework.context.annotation.Scope;
import org.springframework.stereotype.Component;
import java.util.concurrent.ExecutorService;
import java.util.function.Supplier;

/**
 * Login screen, and — on the very first launch, while no admin exists —
 * the "Create admin account" setup screen. "Forgot password?" switches
 * the same form to set a new password directly for an existing admin
 * username (no old password or recovery code — a deliberate choice for
 * this single-computer simulation, documented in the README). Passwords
 * are always masked (banking-style: no show-password toggle). Setup and
 * forgot-password enforce the banking-grade password policy with a live
 * checklist; login does not,
 * so an admin created under an older policy can still sign in. Database
 * work (including the deliberately slow BCrypt check) runs on the
 * background executor.
 */
@Component @Scope("prototype")
public class LoginController {
    @FXML private Label title, subtitle, message, hint, passwordLabel;
    @FXML private TextField username;
    @FXML private PasswordField password, confirm;
    @FXML private VBox confirmBox, checklistBox;
    @FXML private Button submit;
    @FXML private Hyperlink forgotLink, backLink;
    @FXML private ScrollPane root;
    @FXML private StackPane loginContent;

    private final AuthService auth;
    private final AdminSession session;
    private final ExecutorService executor;
    private final PasswordChecklist checklist = new PasswordChecklist();
    private boolean setupMode;
    private boolean forgotMode;
    private boolean ready;
    private boolean busy;
    private Runnable onAuthenticated = () -> {};

    public LoginController(AuthService auth, AdminSession session, ExecutorService executor) {
        this.auth = auth;
        this.session = session;
        this.executor = executor;
    }

    /** Called by the desktop shell to swap to the main window after login. */
    public void setOnAuthenticated(Runnable onAuthenticated) {
        this.onAuthenticated = onAuthenticated;
    }

    public boolean isSetupMode() { return setupMode; }

    public boolean isForgotMode() { return forgotMode; }

    @FXML private void initialize() {
        // Scroll instead of squeezing the card at small window heights
        // (setup/forgot modes are taller than the minimum window).
        // fitToHeight stays false; the content is at least one viewport
        // tall so the card stays centred when there is room.
        root.setFitToWidth(true);
        root.setFitToHeight(false);
        root.viewportBoundsProperty().addListener((obs, old, bounds) ->
                loginContent.setMinHeight(bounds.getHeight()));
        checklistBox.getChildren().add(checklist);
        username.textProperty().addListener((obs, old, text) -> updateSubmitState());
        password.textProperty().addListener((obs, old, text) -> updateSubmitState());
        confirm.textProperty().addListener((obs, old, text) -> updateSubmitState());
        submit.setDisable(true);
        run(auth::hasAdmin, hasAdmin -> {
            ready = true;
            setSetupMode(!hasAdmin);
            updateSubmitState();
            username.requestFocus();
        });
    }

    private void setSetupMode(boolean setup) {
        setupMode = setup;
        forgotMode = false;
        title.setText(setup ? "Create Admin Account" : "Admin Login");
        subtitle.setText(setup
                ? "First launch: create the admin account for this Finora workspace. "
                        + "You will log in with it every time Finora starts."
                : "Log in to continue to the core banking workspace.");
        passwordLabel.setText("Password");
        confirmBox.setVisible(setup);
        confirmBox.setManaged(setup);
        submit.setText(setup ? "Create Admin Account" : "Log In");
        // Forgot password only makes sense once an admin exists.
        forgotLink.setVisible(!setup);
        forgotLink.setManaged(!setup);
        backLink.setVisible(false);
        backLink.setManaged(false);
        hint.setText(setup
                ? "Choose a strong password. It is stored securely and cannot be seen by anyone."
                : "Your password is stored securely and cannot be seen by anyone.");
        updateSubmitState();
    }

    /** "Forgot password?" — set a new password directly for the username. */
    @FXML private void showForgotPassword() {
        forgotMode = true;
        hideMessage();
        password.clear();
        confirm.clear();
        title.setText("Forgot Password");
        subtitle.setText("Enter your admin username and choose a new password. "
                + "The old password will stop working.");
        passwordLabel.setText("New password");
        confirmBox.setVisible(true);
        confirmBox.setManaged(true);
        submit.setText("Set New Password");
        forgotLink.setVisible(false);
        forgotLink.setManaged(false);
        backLink.setVisible(true);
        backLink.setManaged(true);
        hint.setText("Choose a strong password. It is stored securely and cannot be seen by anyone.");
        updateSubmitState();
        username.requestFocus();
    }

    /** Back from forgot-password to the plain login form. */
    @FXML private void showLogin() {
        hideMessage();
        password.clear();
        confirm.clear();
        setSetupMode(false);
        password.requestFocus();
    }

    /** Setup/forgot submit stays disabled until every policy rule passes. */
    private void updateSubmitState() {
        boolean policyOk = checklist.update(
                username.getText(), password.getText(), confirm.getText());
        submit.setDisable(!ready || busy || ((setupMode || forgotMode) && !policyOk));
    }

    @FXML private void submit() {
        String name = username.getText() == null ? "" : username.getText().trim();
        String secret = password.getText() == null ? "" : password.getText();
        String repeated = confirm.getText() == null ? "" : confirm.getText();
        if (name.isBlank() || secret.isBlank()) {
            showMessage(forgotMode
                    ? "Enter your username and a new password."
                    : "Enter your username and password.", false);
            return;
        }
        if (forgotMode && !confirmReset(name)) {
            return;
        }
        hideMessage();
        busy = true;
        updateSubmitState();
        if (setupMode) {
            run(() -> auth.createAdmin(name, secret, repeated), created -> {
                // Straight to the login form so the new credentials are proven once.
                busy = false;
                setSetupMode(false);
                password.clear();
                confirm.clear();
                showMessage("Admin account created. Log in to continue.", true);
                updateSubmitState();
                password.requestFocus();
            });
        } else if (forgotMode) {
            run(() -> auth.forgotPassword(name, secret, repeated), canonical -> {
                busy = false;
                setSetupMode(false);
                username.setText(canonical);
                password.clear();
                confirm.clear();
                showMessage("Password updated. Log in with your new password.", true);
                updateSubmitState();
                password.requestFocus();
            });
        } else {
            run(() -> auth.login(name, secret), account -> {
                busy = false;
                session.signIn(account.username());
                onAuthenticated.run();
            });
        }
    }

    /** Asks before replacing the password, so a stray click cannot lock anyone out. */
    private boolean confirmReset(String name) {
        Alert alert = new Alert(Alert.AlertType.CONFIRMATION);
        alert.setTitle("Reset password");
        alert.setHeaderText("Replace the password for \"" + name + "\"?");
        alert.setContentText("The current password for this admin username will stop "
                + "working, and the new password you entered will be used from now on.");
        if (submit.getScene() != null) {
            alert.initOwner(submit.getScene().getWindow());
        }
        return alert.showAndWait().filter(ButtonType.OK::equals).isPresent();
    }

    private <T> void run(Supplier<T> operation, java.util.function.Consumer<T> onSuccess) {
        Task<T> task = new Task<>() {
            @Override protected T call() { return operation.get(); }
        };
        task.setOnSucceeded(event -> onSuccess.accept(task.getValue()));
        task.setOnFailed(event -> {
            busy = false;
            updateSubmitState();
            Throwable problem = task.getException();
            showMessage(problem instanceof BankingException
                    ? problem.getMessage()
                    : "Unable to reach the database. Check the connection and try again.", false);
        });
        executor.execute(task);
    }

    private void showMessage(String text, boolean success) {
        message.setText(text);
        message.getStyleClass().setAll("label", "login-message", success ? "success" : "error");
        message.setVisible(true);
        message.setManaged(true);
    }

    private void hideMessage() {
        message.setVisible(false);
        message.setManaged(false);
    }
}
