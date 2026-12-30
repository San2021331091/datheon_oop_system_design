package com.parking.infrastructure.configuration;


import org.springframework.boot.SpringApplication;
import org.springframework.boot.env.EnvironmentPostProcessor;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.core.env.MapPropertySource;
import java.io.IOException;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;

/**
 * Database selection, in order:
 * 1. DATABASE_URL environment variable (postgres://...)
 * 2. PARKING_ENV_FILE pointing at a .env file containing DATABASE_URL
 * 3. ./.env in the working directory
 * 4. ../../task1/finora/.env relative to the working directory (reuses the Task 1
 *    Prisma Postgres database, but in its own "smart_parking" schema)
 * 5. Embedded H2 file database (offline fallback, zero setup)
 * The .env value is never logged or shown anywhere.
 */
public class DatabaseEnvironmentPostProcessor implements EnvironmentPostProcessor {
    @Override
    public void postProcessEnvironment(ConfigurableEnvironment env, SpringApplication application) {
        String schema = firstNonBlank(env.getProperty("PARKING_DB_SCHEMA"), "smart_parking");
        String databaseUrl = firstNonBlank(env.getProperty("DATABASE_URL"), readEnvFile(env));
        Map<String, Object> props = new HashMap<>();
        if (databaseUrl != null && (databaseUrl.startsWith("postgres://") || databaseUrl.startsWith("postgresql://"))) {
            Parsed parsed = parse(databaseUrl);
            String jdbc = "jdbc:postgresql://" + parsed.host() + ":" + parsed.port() + "/" + parsed.database()
                + "?sslmode=require&currentSchema=" + schema;
            props.put("spring.datasource.url", jdbc);
            props.put("spring.datasource.username", parsed.username());
            props.put("spring.datasource.password", parsed.password());
            props.put("spring.datasource.driver-class-name", "org.postgresql.Driver");
            props.put("spring.jpa.database-platform", "org.hibernate.dialect.PostgreSQLDialect");
            props.put("spring.flyway.locations", "classpath:db/migration/common,classpath:db/migration/postgresql");
            props.put("parking.database.mode", "postgresql");
        } else {
            props.put("spring.datasource.url",
                "jdbc:h2:file:./data/smart-parking;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;AUTO_SERVER=TRUE");
            props.put("spring.datasource.username", "sa");
            props.put("spring.datasource.password", "");
            props.put("spring.datasource.driver-class-name", "org.h2.Driver");
            props.put("spring.jpa.database-platform", "org.hibernate.dialect.H2Dialect");
            props.put("spring.flyway.locations", "classpath:db/migration/common,classpath:db/migration/h2");
            props.put("parking.database.mode", "h2");
        }
        props.put("spring.flyway.schemas", schema);
        props.put("spring.flyway.default-schema", schema);
        props.put("spring.flyway.create-schemas", "true");
        props.put("spring.jpa.properties.hibernate.default_schema", schema);
        env.getPropertySources().addFirst(new MapPropertySource("parkingDatabase", props));
    }

    private String readEnvFile(ConfigurableEnvironment env) {
        List<Path> candidates = new ArrayList<>();
        String explicit = env.getProperty("PARKING_ENV_FILE");
        if (explicit != null && !explicit.isBlank()) candidates.add(Path.of(explicit));
        candidates.add(Path.of(".env"));
        candidates.add(Path.of("..", "..", "task1", "finora", ".env"));
        candidates.add(Path.of("..", "task1", "finora", ".env"));
        for (Path candidate : candidates) {
            try {
                if (!Files.isRegularFile(candidate)) continue;
                for (String line : Files.readAllLines(candidate)) {
                    String trimmed = line.trim();
                    if (trimmed.startsWith("DATABASE_URL=")) {
                        String value = trimmed.substring("DATABASE_URL=".length()).trim();
                        if ((value.startsWith("\"") && value.endsWith("\"")) || (value.startsWith("'") && value.endsWith("'")))
                            value = value.substring(1, value.length() - 1);
                        if (!value.isBlank()) return value;
                    }
                }
            } catch (IOException ignored) {
                // Unreadable .env: fall through to the next candidate / H2.
            }
        }
        return null;
    }

    record Parsed(String host, int port, String database, String username, String password) {}
    static Parsed parse(String url) {
        String rest = url.replaceFirst("^postgres(ql)?://", "");
        int at = rest.lastIndexOf('@');
        String credentials = at >= 0 ? rest.substring(0, at) : "";
        String hostPart = at >= 0 ? rest.substring(at + 1) : rest;
        int slash = hostPart.indexOf('/');
        String hostPort = slash >= 0 ? hostPart.substring(0, slash) : hostPart;
        String database = slash >= 0 ? hostPart.substring(slash + 1) : "postgres";
        int q = database.indexOf('?');
        if (q >= 0) database = database.substring(0, q);
        String host = hostPort; int port = 5432;
        int colon = hostPort.lastIndexOf(':');
        if (colon > 0) { host = hostPort.substring(0, colon); port = Integer.parseInt(hostPort.substring(colon + 1)); }
        // Prisma pooled host -> direct twin (transaction pooling breaks JDBC metadata/migrations).
        if (host.equals("pooled.db.prisma.io")) host = "db.prisma.io";
        String username = "", password = "";
        int c = credentials.indexOf(':');
        if (c >= 0) { username = decode(credentials.substring(0, c)); password = decode(credentials.substring(c + 1)); }
        else username = decode(credentials);
        return new Parsed(host, port, decode(database), username, password);
    }
    private static String decode(String s) { return URLDecoder.decode(s, StandardCharsets.UTF_8); }
    private static String firstNonBlank(String a, String b) { return a != null && !a.isBlank() ? a : b; }
}
