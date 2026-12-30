package com.parking.desktop.util;


import javafx.application.Platform;
import javafx.scene.control.Alert;
import javafx.scene.control.Label;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import com.parking.domain.exception.ParkingException;
import java.util.concurrent.Callable;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Consumer;
public final class Ui {
    private Ui() {}
    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("dd MMM yyyy, hh:mm a");
    /** Background pool so service/database calls never block the JavaFX Application Thread. */
    private static final ExecutorService BACKGROUND = Executors.newCachedThreadPool(r -> {
        Thread t = new Thread(r, "parking-background"); t.setDaemon(true); return t;
    });
    /** Runs a direct service call off the UI thread and delivers the result like load(). */
    public static <T> void async(Callable<T> work, Label status, Consumer<T> onOk) {
        load(CompletableFuture.supplyAsync(() -> {
            try { return work.call(); }
            catch (RuntimeException e) { throw e; }
            catch (Exception e) { throw new IllegalStateException(e); }
        }, BACKGROUND), status, onOk);
    }
    /** Friendly message for the user: domain/validation messages as-is, anything else generic. */
    public static String friendly(Throwable error) {
        Throwable cause = error;
        while (cause != null && !(cause instanceof ParkingException)
                && !(cause instanceof IllegalArgumentException) && cause.getCause() != null)
            cause = cause.getCause();
        if (cause instanceof ParkingException || cause instanceof IllegalArgumentException)
            return cause.getMessage();
        return "Something went wrong. Please try again.";
    }
    public static String time(LocalDateTime t) { return t == null ? "-" : FMT.format(t); }
    public static String money(String currency, BigDecimal v) {
        return (currency == null ? "BDT" : currency) + " " + (v == null ? "0.00" : v.toPlainString());
    }
    public static String pretty(String enumName) {
        if (enumName == null) return "-";
        String[] parts = enumName.toLowerCase().split("_");
        StringBuilder sb = new StringBuilder();
        for (String p : parts) { if (!sb.isEmpty()) sb.append(' '); sb.append(Character.toUpperCase(p.charAt(0))).append(p.substring(1)); }
        return sb.toString();
    }
    public static <T> void load(CompletableFuture<T> future, Label status, Consumer<T> onOk) {
        if (status != null) status.setText("Loading...");
        future.whenComplete((result, error) -> Platform.runLater(() -> {
            if (error != null) {
                if (status != null) status.setText(friendly(error));
                else error(friendly(error));
            } else {
                if (status != null) status.setText("");
                onOk.accept(result);
            }
        }));
    }
    public static void error(String message) {
        Alert alert = new Alert(Alert.AlertType.ERROR, message == null ? "Something went wrong." : message);
        alert.setHeaderText("Smart Parking"); alert.showAndWait();
    }
    public static void info(String message) {
        Alert alert = new Alert(Alert.AlertType.INFORMATION, message);
        alert.setHeaderText("Smart Parking"); alert.showAndWait();
    }
}
