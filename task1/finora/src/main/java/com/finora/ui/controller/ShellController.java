package com.finora.ui.controller;

import com.finora.ui.navigation.*;
import javafx.animation.*;
import javafx.application.Platform;
import javafx.fxml.FXML;
import javafx.geometry.Orientation;
import javafx.geometry.Rectangle2D;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.input.ScrollEvent;
import javafx.scene.image.ImageView;
import javafx.scene.layout.*;
import javafx.util.Duration;
import com.finora.service.DatabaseStatusService;
import com.finora.service.AdminSession;
import com.finora.service.NotificationService;
import org.springframework.stereotype.Component;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import static org.kordamp.ikonli.bootstrapicons.BootstrapIcons.*;

@Component
public class ShellController {
    @FXML private VBox navigation, loading, sidebar;
    @FXML private StackPane content, banner;
    @FXML private ScrollPane contentScroll, navScroll;
    @FXML private HBox body;
    @FXML private ImageView building;
    @FXML private Region divider;
    @FXML private Label feedback, connection, time, avatar, indicator, profileName, profileDetail, headline, motto;
    private final Workspace workspace;
    private final DatabaseStatusService database;
    private final NotificationService notifications;
    private final AdminSession session;
    private Button alertsButton;
    private final Clock clock;
    private final ExecutorService executor;
    private boolean checking;

    public ShellController(Workspace workspace, DatabaseStatusService database, NotificationService notifications,
                           AdminSession session, Clock clock, ExecutorService executor) {
        this.workspace = workspace;
        this.database = database;
        this.notifications = notifications;
        this.session = session;
        this.clock = clock;
        this.executor = executor;
    }

    @FXML private void initialize() {
        workspace.attach(content, feedback);
        setupScrolling();
        body.widthProperty().addListener((obs, old, width) -> applyResponsiveLayout(width.doubleValue()));
        applyResponsiveLayout(body.getWidth());
        feedback.managedProperty().bind(feedback.visibleProperty());
        feedback.setOnMouseClicked(event -> feedback.setVisible(false));
        building.setViewport(new Rectangle2D(746, 29, 548, 88));
        building.fitWidthProperty().bind(banner.widthProperty());
        avatar.setGraphic(Views.icon(PERSON_CIRCLE, 42));
        time.setGraphic(Views.icon(CLOCK, 15));
        for (var page : Page.values()) {
            Button button = new Button(page.label, Views.icon(page.icon, 18));
            button.getStyleClass().add("nav");
            button.setMaxWidth(Double.MAX_VALUE);
            button.setId("go-" + page.name());
            button.setOnAction(event -> workspace.show(page));
            workspace.page().addListener((obs, old, current) -> {
                button.getStyleClass().remove("selected");
                if (current == page) button.getStyleClass().add("selected");
            });
            if (page == Page.ALERTS) alertsButton = button;
            navigation.getChildren().add(button);
        }
        profileName.setText(session.currentUsername() != null ? session.currentUsername() : "Admin");
        Button logout = new Button("Logout", Views.icon(BOX_ARROW_LEFT, 18));
        logout.setMaxWidth(Double.MAX_VALUE);
        logout.getStyleClass().add("nav");
        logout.setId("logout");
        logout.setOnAction(e -> session.signOut());
        navigation.getChildren().add(logout);
        Button exit = new Button("Exit Finora", Views.icon(BOX_ARROW_RIGHT, 18));
        exit.setMaxWidth(Double.MAX_VALUE);
        exit.getStyleClass().add("nav");
        exit.setOnAction(e -> Platform.exit());
        navigation.getChildren().add(exit);
        body.disableProperty().bind(workspace.busy());
        loading.visibleProperty().bind(workspace.busy());
        Timeline timer = new Timeline(new KeyFrame(Duration.seconds(15), e -> refreshStatus()));
        timer.setCycleCount(Animation.INDEFINITE);
        timer.play();
        refreshStatus();
        workspace.show(Page.DASHBOARD);
    }

    /**
     * Page scrolling. The content ScrollPane must NOT fitToHeight: that
     * squeezed every page into the viewport height, so panels clipped and
     * no scrollbar ever appeared (Pay &amp; Transfer was the worst case).
     * Instead the content is at least one viewport tall (so short pages
     * still fill the window and tables can grow) and taller whenever the
     * page's natural height needs it, which is what makes it scroll.
     */
    private void setupScrolling() {
        contentScroll.setFitToWidth(true);
        contentScroll.setFitToHeight(false);
        contentScroll.setVbarPolicy(ScrollPane.ScrollBarPolicy.ALWAYS);
        contentScroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.AS_NEEDED);
        contentScroll.viewportBoundsProperty().addListener((obs, old, bounds) ->
                content.setMinHeight(bounds.getHeight()));
        navScroll.setFitToWidth(true);
        navScroll.setFitToHeight(false);
        navScroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        navScroll.setVbarPolicy(ScrollPane.ScrollBarPolicy.AS_NEEDED);
        // Every page opens at the top, never halfway down the last page.
        workspace.page().addListener((obs, old, current) -> {
            contentScroll.setVvalue(0);
            contentScroll.setHvalue(0);
        });
        // A table/list under the cursor swallows wheel events even when its
        // rows cannot scroll any further, which made whole screens feel
        // unscrollable. Forward the wheel to the page in that case; while
        // the inner control can still scroll, leave the event to it.
        contentScroll.addEventFilter(ScrollEvent.SCROLL, event -> {
            if (event.getDeltaY() == 0 || event.isControlDown()) return;
            Node inner = innerScrollable(event.getTarget());
            if (inner == null || innerCanScroll(inner, event.getDeltaY())) return;
            double viewport = contentScroll.getViewportBounds().getHeight();
            double range = content.getHeight() - viewport;
            if (range <= 0) return;
            contentScroll.setVvalue(clamp01(
                    contentScroll.getVvalue() - event.getDeltaY() / range));
            event.consume();
        });
    }

    private static Node innerScrollable(Object target) {
        Node node = target instanceof Node n ? n : null;
        while (node != null && !(node instanceof ScrollPane)) {
            if (node instanceof TableView<?> || node instanceof ListView<?>
                    || node instanceof TreeView<?> || node instanceof TextArea) {
                return node;
            }
            node = node.getParent();
        }
        return null;
    }

    private static boolean innerCanScroll(Node inner, double deltaY) {
        for (Node bar : inner.lookupAll(".scroll-bar")) {
            if (bar instanceof ScrollBar scrollBar
                    && scrollBar.getOrientation() == Orientation.VERTICAL
                    && scrollBar.isVisible()) {
                return scrollBarCanScroll(scrollBar.getValue(),
                        scrollBar.getMin(), scrollBar.getMax(), deltaY);
            }
        }
        return false;
    }

    /** deltaY &gt; 0 is wheel-up (towards min), deltaY &lt; 0 is wheel-down. */
    static boolean scrollBarCanScroll(double value, double min, double max, double deltaY) {
        if (max <= min) return false;
        return deltaY < 0 ? value < max - 0.001 : value > min + 0.001;
    }

    static double clamp01(double value) {
        return Math.max(0, Math.min(1, value));
    }

    private void applyResponsiveLayout(double width) {
        if (width <= 0) return;
        boolean compact = width < 1180;
        boolean narrow = width < 960;
        banner.setManaged(!compact);
        banner.setVisible(!compact);
        headline.setManaged(!compact);
        headline.setVisible(!compact);
        divider.setManaged(!compact);
        divider.setVisible(!compact);
        profileDetail.setManaged(!narrow);
        profileDetail.setVisible(!narrow);
        motto.setManaged(!narrow);
        motto.setVisible(!narrow);
        double widthValue = narrow ? 176 : compact ? 184 : 214;
        sidebar.setMinWidth(widthValue);
        sidebar.setPrefWidth(widthValue);
        sidebar.setMaxWidth(widthValue);
    }

    private void refreshStatus() {
        time.setText(LocalDateTime.now(clock).format(DateTimeFormatter.ofPattern("MMM d, yyyy   hh:mm a", Locale.ENGLISH)));
        if (checking) return;
        checking = true;
        CompletableFuture.supplyAsync(database::serverVersion, executor)
                .whenComplete((result, failure) -> Platform.runLater(() -> {
                    checking = false;
                    connection.setText(result != null ? "Connected to database"
                            : "Database disconnected");
                    indicator.setStyle("-fx-text-fill: " + (result != null ? "#34d399" : "#ff745d"));
                }));
        CompletableFuture.supplyAsync(notifications::unreadCount, executor)
                .whenComplete((unread, failure) -> Platform.runLater(() -> {
                    if (alertsButton != null && unread != null) {
                        alertsButton.setText(unread > 0 ? "Alerts (" + unread + ")" : "Alerts");
                    }
                }));
    }
}
