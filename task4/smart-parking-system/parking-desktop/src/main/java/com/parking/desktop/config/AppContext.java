package com.parking.desktop.config;


import java.util.function.Consumer;

/** Small shared UI state: page navigation and the configured currency. */
public final class AppContext {
    private static Consumer<String> navigator;
    private static String currency = "BDT";
    private AppContext() {}
    public static void setNavigator(Consumer<String> nav) { navigator = nav; }
    public static void navigate(String page) { if (navigator != null) navigator.accept(page); }
    public static String currency() { return currency; }
    public static void setCurrency(String c) { if (c != null && !c.isBlank()) currency = c; }
}
