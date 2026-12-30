package com.finora.ui.navigation;

import com.finora.domain.TransactionType;
import com.finora.exception.BankingException;
import javafx.beans.property.*;
import javafx.concurrent.Task;
import javafx.fxml.FXMLLoader;
import javafx.scene.control.*;
import javafx.scene.layout.StackPane;
import org.springframework.context.ApplicationContext;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.stereotype.Component;
import java.io.IOException;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.function.Consumer;
import java.util.function.Supplier;

@Component
public class Workspace {
    private final ExecutorService executor;
    private final ApplicationContext context;
    private final BooleanProperty busy = new SimpleBooleanProperty();
    private final ObjectProperty<Page> page = new SimpleObjectProperty<>();
    private StackPane content;
    private Label feedback;
    private final Deque<Runnable> pendingLoads = new ArrayDeque<>();
    private Long accountId;
    private TransactionType operation;
    private boolean creating;

    public Workspace(ExecutorService executor, ApplicationContext context) {
        this.executor = executor;
        this.context = context;
    }

    public void attach(StackPane content, Label feedback) {
        this.content = content;
        this.feedback = feedback;
    }

    public ReadOnlyBooleanProperty busy() { return busy; }
    public ReadOnlyObjectProperty<Page> page() { return page; }
    public Long accountId() { return accountId; }
    public TransactionType operation() { return operation; }
    public boolean creating() { return creating; }

    public void show(Page target) { open(target, null, null, false); }
    public void createAccount() { open(Page.ACCOUNTS, null, null, true); }
    public void details(long id) { open(Page.ACCOUNTS, id, null, false); }
    public void transact(Long id, TransactionType type) { open(Page.TRANSACTIONS, id, type, false); }
    public void history(Long id) { open(Page.LEDGER, id, null, false); }

    private void open(Page target, Long id, TransactionType type, boolean create) {
        accountId = id;
        operation = type;
        creating = create;
        feedback.setVisible(false);
        String path = "/fxml/" + target.name().toLowerCase(Locale.ROOT) + ".fxml";
        FXMLLoader loader = new FXMLLoader(getClass().getResource(path));
        loader.setControllerFactory(context::getBean);
        try {
            content.getChildren().setAll((javafx.scene.Node) loader.load());
            page.set(target);
        } catch (IOException ex) {
            throw new IllegalStateException("Could not load " + path, ex);
        }
    }

    public boolean confirm(String title, String summary) {
        ButtonType confirm = new ButtonType("Confirm", ButtonBar.ButtonData.OK_DONE);
        Alert dialog = new Alert(Alert.AlertType.CONFIRMATION, summary, confirm, ButtonType.CANCEL);
        dialog.initOwner(content.getScene().getWindow());
        dialog.setTitle("Finora · " + title);
        dialog.setHeaderText(title);
        return dialog.showAndWait().orElse(ButtonType.CANCEL) == confirm;
    }

    public void success(String message) { message(message, "success"); }
    public void error(String message) { message(message, "error"); }

    private void message(String text, String style) {
        feedback.getStyleClass().setAll("label", "notice", style);
        feedback.setText(text);
        feedback.setVisible(true);
    }

    /**
     * Runs a database operation off the JavaFX thread. Loads are QUEUED, never
     * dropped: pages with several tabs (Cards/Goals/Loans, Pay/Scheduled)
     * initialise all their controllers at once, and dropping a load while
     * another tab was busy left its account picker permanently empty.
     */
    public <T> void load(Supplier<T> operation, Consumer<T> onSuccess) {
        Runnable start = () -> {
            busy.set(true);
            Task<T> task = new Task<>() {
                @Override protected T call() { return operation.get(); }
            };
            task.setOnSucceeded(event -> {
                try {
                    onSuccess.accept(task.getValue());
                } finally {
                    runNextLoad();
                }
            });
            task.setOnFailed(event -> {
                Throwable problem = task.getException();
                if (problem instanceof BankingException) error(problem.getMessage());
                else if (problem instanceof OptimisticLockingFailureException) error("Account changed. Reload and try again.");
                else error("Unable to complete the operation. Check the database connection and retry.");
                runNextLoad();
            });
            executor.execute(task);
        };
        if (busy.get()) pendingLoads.addLast(start);
        else start.run();
    }

    private void runNextLoad() {
        Runnable next = pendingLoads.pollFirst();
        if (next != null) next.run();
        else busy.set(false);
    }
}
