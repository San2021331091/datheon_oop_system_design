package com.portfolio.order.config;

public final class DatabaseConfigManager {
    private static final DatabaseConfigManager INSTANCE = new DatabaseConfigManager();

    private final String url;
    private final String username;
    private final String driverClassName;

    private DatabaseConfigManager() {
        url = System.getProperty("ORDER_DB_URL",
                System.getenv().getOrDefault("ORDER_DB_URL", "jdbc:h2:mem:orders;DB_CLOSE_DELAY=-1"));
        username = System.getProperty("ORDER_DB_USERNAME",
                System.getenv().getOrDefault("ORDER_DB_USERNAME", "sa"));
        driverClassName = System.getProperty("ORDER_DB_DRIVER",
                System.getenv().getOrDefault("ORDER_DB_DRIVER", "org.h2.Driver"));
    }

    public static DatabaseConfigManager getInstance() {
        return INSTANCE;
    }

    public String getUrl() {
        return url;
    }

    public String getUsername() {
        return username;
    }

    public String getPassword() {
        return System.getProperty("ORDER_DB_PASSWORD",
                System.getenv().getOrDefault("ORDER_DB_PASSWORD", ""));
    }

    public String getDriverClassName() {
        return driverClassName;
    }
}
