package com.finora.config;

import java.net.ConnectException;
import java.net.NoRouteToHostException;
import java.net.SocketTimeoutException;
import java.net.UnknownHostException;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import javax.net.ssl.SSLException;

/**
 * Turns a Spring startup failure into a plain, safe explanation for the
 * desktop dialog and console log. The real cause (auth, DNS, timeout, SSL,
 * migration) is categorised from the exception chain; connection strings,
 * usernames and passwords are never included in any message produced here.
 */
public final class StartupFailureClassifier {

    public enum Category { CONFIG, AUTH, CONNECTION, SSL, MIGRATION, UNKNOWN }

    public record Result(Category category, String userMessage, String logLine) {}

    private StartupFailureClassifier() {}

    public static Result classify(Throwable failure) {
        List<Throwable> chain = new ArrayList<>();
        for (Throwable cause = failure; cause != null && chain.size() < 30; cause = cause.getCause()) {
            chain.add(cause);
            if (cause.getCause() == cause) break;
        }

        // 1) Our own configuration errors already carry safe instructions.
        for (Throwable cause : chain) {
            String message = cause.getMessage();
            if (message != null && isSafeConfigMessage(message)) {
                return result(Category.CONFIG, redact(message));
            }
        }
        // 2) Authentication / authorization (PostgreSQL SQLState class 28).
        for (Throwable cause : chain) {
            String state = sqlState(cause);
            String text = text(cause);
            if ((state != null && state.startsWith("28"))
                    || text.contains("password authentication failed")
                    || text.contains("authentication failed")
                    || text.contains("no pg_hba.conf entry")
                    || text.contains("invalid authorization")) {
                return result(Category.AUTH,
                        "Finora could not sign in to the database.\n\n"
                        + "The saved connection details may be incomplete or out of date. "
                        + "Check the app configuration file (see the README), then start "
                        + "Finora again. Never share connection details or passwords in chat.");
            }
        }
        // 3) SSL / certificate problems.
        for (Throwable cause : chain) {
            String text = text(cause);
            if (cause instanceof SSLException
                    || cause.getClass().getName().contains("SSL")
                    || text.contains("ssl handshake")
                    || text.contains("pkix path")
                    || text.contains("certificate")
                    || text.contains("sslmode")) {
                return result(Category.SSL,
                        "Finora could not make a secure connection to the database.\n\n"
                        + "Check the app configuration file (see the README) and make sure "
                        + "no antivirus or firewall is blocking secure connections. "
                        + "Then start Finora again.");
            }
        }
        // 4) Network reachability: DNS, refused, timeout, database paused/starting.
        for (Throwable cause : chain) {
            String state = sqlState(cause);
            String text = text(cause);
            if (cause instanceof UnknownHostException
                    || cause instanceof ConnectException
                    || cause instanceof SocketTimeoutException
                    || cause instanceof NoRouteToHostException
                    || "08001".equals(state) || "08004".equals(state) || "08006".equals(state)
                    || "57P03".equals(state) || "57P01".equals(state)
                    || text.contains("connection refused")
                    || text.contains("connection attempt failed")
                    || text.contains("could not translate host")
                    || text.contains("unknownhost")
                    || text.contains("timed out")
                    || text.contains("timeout")
                    || text.contains("the database system is starting up")
                    || text.contains("terminating connection")) {
                return result(Category.CONNECTION,
                        "Finora could not reach the database.\n\n"
                        + "Your internet may be fine for browsing while this still happens: "
                        + "the database may be starting, or a firewall or antivirus may be "
                        + "blocking the connection.\n\n"
                        + "Check your internet connection and the app configuration file "
                        + "(see the README), then start Finora again.");
            }
        }
        // 5) Flyway migration problems (after auth/connection, which Flyway also wraps).
        for (Throwable cause : chain) {
            String name = cause.getClass().getName().toLowerCase(Locale.ROOT);
            String text = text(cause);
            if (name.contains("flyway") || text.contains("flyway")
                    || text.contains("migration") && text.contains("failed")
                    || text.contains("checksum mismatch")
                    || text.contains("validate failed")) {
                return result(Category.MIGRATION,
                        "Finora connected to the database, but it could not finish "
                        + "preparing it.\n\n"
                        + "This can happen if the database already contains data from "
                        + "another app or an earlier incomplete setup. See the README "
                        + "for setup guidance, then start Finora again.");
            }
        }
        return result(Category.UNKNOWN,
                "Finora could not start.\n\n"
                + "Please try again. If it keeps happening, check the app configuration "
                + "file (see the README). Never share connection details or passwords.");
    }

    /** Safe one-line-per-cause summary: class names and SQLState only, no messages. */
    public static String safeCauseChain(Throwable failure) {
        StringBuilder out = new StringBuilder();
        int depth = 0;
        for (Throwable cause = failure; cause != null && depth < 15; cause = cause.getCause(), depth++) {
            if (depth > 0) out.append("\n  Caused by: ");
            out.append(cause.getClass().getName());
            String state = sqlState(cause);
            if (state != null) out.append(" (SQLState ").append(state).append(')');
            if (cause.getCause() == cause) break;
        }
        return out.toString();
    }

    private static Result result(Category category, String userMessage) {
        String firstLine = userMessage.lines().findFirst().orElse("");
        return new Result(category, userMessage,
                "Finora startup failed [" + category + "]: " + firstLine);
    }

    private static boolean isSafeConfigMessage(String message) {
        return message.startsWith("Finora is not set up yet")
                || message.startsWith("The database connection")
                || message.startsWith("The database setting");
    }

    /** Removes anything that looks like credentials embedded in a URL. */
    static String redact(String message) {
        return message.replaceAll("(?i)(postgres(?:ql)?://)[^\\s/@:]+:[^\\s/@]+@", "$1***:***@")
                .replaceAll("(?i)(password\\s*=\\s*)\\S+", "$1***");
    }

    private static String sqlState(Throwable cause) {
        return cause instanceof SQLException sql ? sql.getSQLState() : null;
    }

    private static String text(Throwable cause) {
        String message = cause.getMessage();
        return message == null ? "" : message.toLowerCase(Locale.ROOT);
    }
}
