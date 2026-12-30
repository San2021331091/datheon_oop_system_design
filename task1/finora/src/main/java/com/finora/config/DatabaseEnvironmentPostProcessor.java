package com.finora.config;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.context.config.ConfigDataEnvironmentPostProcessor;
import org.springframework.boot.env.EnvironmentPostProcessor;
import org.springframework.core.Ordered;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.core.env.MapPropertySource;

import java.util.HashMap;
import java.util.Map;

/**
 * Wires Finora to Prisma Postgres (the default database) from plain
 * connection strings, without Docker or a local PostgreSQL install.
 *
 * <ul>
 *   <li>{@code DATABASE_URL} — pooled or direct string from the Prisma Console.
 *       A pooled Prisma string is converted to its direct twin for this
 *       single-instance desktop app (see below), unless
 *       {@code FINORA_USE_POOLED=true} opts back into pooled runtime.</li>
 *   <li>{@code DIRECT_URL} — direct string; used by Flyway migrations, because
 *       the pooled endpoint (PgBouncer, transaction mode) has no session state.
 *       Optional: when absent, the direct string is derived from a pooled
 *       Prisma DATABASE_URL by swapping the host (same credentials), so
 *       DATABASE_URL alone is enough.</li>
 *   <li>{@code DB_URL}/{@code DB_USERNAME}/{@code DB_PASSWORD} — JDBC override
 *       kept as an offline/local fallback (for example the optional Docker
 *       Compose database).</li>
 *   <li>{@code FINORA_DB_SCHEMA} — schema inside the database (default
 *       {@code public}); set it when Finora shares one Prisma database with
 *       another app instead of having its own database.</li>
 * </ul>
 *
 * Values come from the process environment or {@code finora/.env} (imported in
 * application.yml). Credentials are only handed to Spring's datasource
 * properties — never logged or shown in the UI.
 */
public class DatabaseEnvironmentPostProcessor implements EnvironmentPostProcessor, Ordered {

    public static final String MISSING_FLAG = "finora.database.missing";
    public static final String FRIENDLY_MESSAGE =
            "Finora is not set up yet.\n\n"
            + "The database connection is not configured. Check the app "
            + "configuration file, then start Finora again.\n\n"
            + "See the README for setup instructions. Never share connection "
            + "details or passwords in chat.";

    @Override
    public void postProcessEnvironment(ConfigurableEnvironment environment, SpringApplication application) {
        String schema = trimToNull(environment.getProperty("FINORA_DB_SCHEMA"));
        if (schema == null) schema = "public";
        PostgresConnectionString.validateSchema(schema);

        String databaseUrl = trimToNull(environment.getProperty("DATABASE_URL"));
        String directUrl = trimToNull(environment.getProperty("DIRECT_URL"));
        String jdbcOverride = trimToNull(environment.getProperty("DB_URL"));

        PostgresConnectionString runtime;
        PostgresConnectionString flyway;
        if (databaseUrl != null) {
            // Finora is a single desktop instance, so it connects directly
            // even when DATABASE_URL is the pooled Prisma string: the pooled
            // endpoint (PgBouncer, transaction mode) rejects some JDBC
            // startup parameters and has no session state, which can make
            // the runtime connection fail while Flyway (direct) succeeds.
            // The pooled string is still accepted; its direct twin (same
            // credentials, db.prisma.io host) is used for both.
            PostgresConnectionString parsed = PostgresConnectionString.parse(databaseUrl, schema);
            boolean usePooled = Boolean.parseBoolean(
                    trimToNull(environment.getProperty("FINORA_USE_POOLED")));
            runtime = usePooled ? parsed : parsed.directTwin();
            flyway = directUrl != null
                    ? PostgresConnectionString.parse(directUrl, schema).directTwin()
                    : parsed.directTwin();
        } else if (jdbcOverride != null) {
            runtime = PostgresConnectionString.parse(jdbcOverride, schema);
            // A bare JDBC override may carry credentials separately.
            String user = trimToNull(environment.getProperty("DB_USERNAME"));
            String pass = PostgresConnectionString.normalize(environment.getProperty("DB_PASSWORD"));
            if (runtime.username() == null && user != null) {
                runtime = new PostgresConnectionString(runtime.jdbcUrl(), user, pass,
                        runtime.host(), runtime.pooled(), runtime.schema());
            }
            flyway = directUrl != null ? PostgresConnectionString.parse(directUrl, schema) : runtime.directTwin();
        } else {
            // Tests inject spring.datasource.* directly; DatabaseConfig turns
            // this flag into the friendly message when nothing was injected.
            environment.getPropertySources().addFirst(new MapPropertySource(
                    "finoraDatabaseMissing", Map.of(MISSING_FLAG, "true")));
            return;
        }

        Map<String, Object> properties = new HashMap<>();
        properties.put("spring.datasource.url", runtime.jdbcUrl());
        if (runtime.username() != null) properties.put("spring.datasource.username", runtime.username());
        if (runtime.password() != null) properties.put("spring.datasource.password", runtime.password());
        properties.put("spring.flyway.url", flyway.jdbcUrl());
        if (flyway.username() != null) properties.put("spring.flyway.user", flyway.username());
        if (flyway.password() != null) properties.put("spring.flyway.password", flyway.password());
        properties.put("spring.flyway.schemas", runtime.schema());
        properties.put("spring.flyway.default-schema", runtime.schema());
        properties.put("spring.flyway.create-schemas", "true");
        properties.put("spring.jpa.properties.hibernate.default_schema", runtime.schema());
        properties.put("finora.database.provider", runtime.providerLabel());
        properties.put("finora.database.host", runtime.host());
        properties.put("finora.database.mode", runtime.modeLabel());
        properties.put("finora.database.schema", runtime.schema());
        properties.put(MISSING_FLAG, "false");
        environment.getPropertySources().addFirst(new MapPropertySource("finoraDatabase", properties));
    }

    private static String trimToNull(String value) {
        if (value == null || value.isBlank()) return null;
        String normalized = PostgresConnectionString.normalize(value);
        return normalized == null || normalized.isBlank() ? null : normalized;
    }

    @Override
    public int getOrder() {
        // After application.yml / .env config data has been loaded.
        return ConfigDataEnvironmentPostProcessor.ORDER + 10;
    }
}
