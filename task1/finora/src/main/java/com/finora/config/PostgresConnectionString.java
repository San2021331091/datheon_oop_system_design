package com.finora.config;

import java.net.URI;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

/**
 * Converts a hosted-Postgres connection string (as copied from the Prisma
 * Console, e.g. {@code postgres://user:pass@pooled.db.prisma.io:5432/postgres?sslmode=require})
 * into the JDBC URL plus separate credentials that Spring Data JPA / Flyway need.
 *
 * <p>Prisma ORM itself is JavaScript/TypeScript only, so Finora (Java) talks to
 * Prisma Postgres over plain JDBC. This class is the only place that parses the
 * connection string; credentials are never logged or displayed.
 */
public record PostgresConnectionString(String jdbcUrl, String username, String password,
                                       String host, boolean pooled, String schema) {

    /** Query parameters the PostgreSQL JDBC driver understands; Prisma-ORM-only ones are dropped. */
    private static final Set<String> JDBC_PARAMETERS = Set.of(
            "sslmode", "sslcert", "sslkey", "sslrootcert", "sslfactory",
            "currentSchema", "prepareThreshold", "ApplicationName",
            "connectTimeout", "socketTimeout", "loginTimeout", "options",
            "tcpKeepAlive", "reWriteBatchedInserts", "autosave");

    public boolean isPrisma() {
        return host != null && (host.equals("db.prisma.io") || host.endsWith(".db.prisma.io"));
    }

    public String providerLabel() {
        return "database";
    }

    public String modeLabel() {
        return pooled ? "pooled" : "direct";
    }

    /**
     * The direct (non-pooled) twin of a Prisma pooled connection string:
     * same credentials and database, host {@code pooled.db.prisma.io} swapped
     * for {@code db.prisma.io}, and no PgBouncer prepared-statement setting.
     * Flyway migrations/advisory locks must not run through transaction
     * pooling, so when only DATABASE_URL is configured this derived string is
     * used for Flyway. Non-Prisma or already-direct strings return themselves.
     */
    public PostgresConnectionString directTwin() {
        if (!pooled || !"pooled.db.prisma.io".equals(host)) return this;
        String directJdbc = jdbcUrl
                .replace("://pooled.db.prisma.io", "://db.prisma.io")
                .replace("prepareThreshold=0&", "")
                .replace("&prepareThreshold=0", "")
                .replace("?prepareThreshold=0", "?");
        if (directJdbc.endsWith("?")) directJdbc = directJdbc.substring(0, directJdbc.length() - 1);
        return new PostgresConnectionString(directJdbc, username, password,
                "db.prisma.io", false, schema);
    }

    /**
     * @param raw           {@code postgres://}, {@code postgresql://} or {@code jdbc:postgresql://} string
     * @param defaultSchema schema to use when the string carries no {@code schema} parameter
     */
    public static PostgresConnectionString parse(String raw, String defaultSchema) {
        if (raw == null || raw.isBlank()) {
            throw new IllegalArgumentException("The database connection is not configured. See the README for setup instructions.");
        }
        String value = normalize(raw);
        String lower = value.toLowerCase();
        if (lower.startsWith("prisma+postgres://") || lower.startsWith("prisma://")
                || lower.startsWith("prisma+postgresql://")) {
            // Prisma Accelerate / Data Proxy strings cannot be used over JDBC.
            throw new IllegalArgumentException(
                    "The database connection in the app configuration is the wrong type "
                    + "and Finora cannot use it. See the README for the correct setup, "
                    + "then start Finora again.");
        }
        boolean jdbc = value.startsWith("jdbc:");
        String uriText = jdbc ? value.substring("jdbc:".length()) : value;
        URI uri;
        try {
            uri = URI.create(uriText);
        } catch (IllegalArgumentException bad) {
            throw new IllegalArgumentException(
                    "The database connection in the app configuration is not valid. "
                            + "See the README for the correct setup.", bad);
        }
        String scheme = uri.getScheme() == null ? "" : uri.getScheme().toLowerCase();
        if (!scheme.equals("postgres") && !scheme.equals("postgresql")) {
            throw new IllegalArgumentException(
                    "The database connection in the app configuration is the wrong type. "
                            + "See the README for the correct setup.");
        }
        String host = uri.getHost();
        if (host == null || host.isBlank()) {
            throw new IllegalArgumentException("The database connection in the app "
                    + "configuration is incomplete. See the README for the correct setup.");
        }
        int port = uri.getPort() > 0 ? uri.getPort() : 5432;
        String database = uri.getPath() == null ? "" : uri.getPath().replaceFirst("^/", "");
        if (database.isBlank()) database = "postgres";

        String username = null;
        String password = null;
        String userInfo = uri.getRawUserInfo();
        if (userInfo != null && !userInfo.isBlank()) {
            int split = userInfo.indexOf(':');
            if (split >= 0) {
                username = decode(userInfo.substring(0, split));
                password = decode(userInfo.substring(split + 1));
            } else {
                username = decode(userInfo);
            }
        }

        Map<String, String> query = parseQuery(uri.getRawQuery());
        String schema = firstNonBlank(query.remove("schema"), defaultSchema, "public");
        validateSchema(schema);

        Map<String, String> jdbcQuery = new LinkedHashMap<>();
        query.forEach((key, val) -> {
            if (JDBC_PARAMETERS.contains(key)) jdbcQuery.put(key, val);
        });
        boolean pooled = host.startsWith("pooled.") || host.contains("-pooler");
        if (host.endsWith("db.prisma.io") && !jdbcQuery.containsKey("sslmode")) {
            jdbcQuery.put("sslmode", "require");
        }
        // PgBouncer in transaction mode cannot keep server-side prepared statements.
        if (pooled) jdbcQuery.putIfAbsent("prepareThreshold", "0");
        jdbcQuery.putIfAbsent("currentSchema", schema);

        StringBuilder jdbcUrl = new StringBuilder("jdbc:postgresql://")
                .append(host).append(':').append(port).append('/').append(database);
        if (!jdbcQuery.isEmpty()) {
            jdbcUrl.append('?');
            jdbcQuery.forEach((key, val) -> jdbcUrl.append(key).append('=').append(val).append('&'));
            jdbcUrl.setLength(jdbcUrl.length() - 1);
        }
        return new PostgresConnectionString(jdbcUrl.toString(), username, password, host, pooled, schema);
    }

    /**
     * Cleans a value copied from the Prisma Console / .env file: trims
     * whitespace, strips one pair of surrounding single/double quotes
     * (Console shows {@code DATABASE_URL="postgres://..."} and Spring's
     * .properties import keeps the quotes literal), and drops a pasted
     * {@code DATABASE_URL=} / {@code export } prefix.
     */
    public static String normalize(String raw) {
        if (raw == null) return null;
        String value = raw.trim();
        if (value.regionMatches(true, 0, "export ", 0, 7)) {
            value = value.substring(7).trim();
        }
        for (String prefix : new String[] {"DATABASE_URL=", "DIRECT_URL=", "DB_URL="}) {
            if (value.regionMatches(true, 0, prefix, 0, prefix.length())) {
                value = value.substring(prefix.length()).trim();
                break;
            }
        }
        if (value.length() >= 2
                && ((value.startsWith("\"") && value.endsWith("\""))
                    || (value.startsWith("'") && value.endsWith("'")))) {
            value = value.substring(1, value.length() - 1).trim();
        }
        return value;
    }

    public static void validateSchema(String schema) {
        if (schema == null || !schema.matches("[A-Za-z_][A-Za-z0-9_]*")) {
            throw new IllegalArgumentException(
                    "The database setting in the app configuration is not valid (use only letters, digits and underscores).");
        }
    }

    private static Map<String, String> parseQuery(String rawQuery) {
        Map<String, String> query = new LinkedHashMap<>();
        if (rawQuery == null || rawQuery.isBlank()) return query;
        for (String pair : rawQuery.split("&")) {
            if (pair.isBlank()) continue;
            int split = pair.indexOf('=');
            if (split >= 0) {
                query.put(decode(pair.substring(0, split)), decode(pair.substring(split + 1)));
            } else {
                query.put(decode(pair), "");
            }
        }
        return query;
    }

    private static String decode(String value) {
        // Percent-decode only: a raw '+' in credentials is a literal plus, not a space.
        return URLDecoder.decode(value.replace("+", "%2B"), StandardCharsets.UTF_8);
    }

    private static String firstNonBlank(String... values) {
        for (String value : values) {
            if (value != null && !value.isBlank()) return value.trim();
        }
        return null;
    }
}
