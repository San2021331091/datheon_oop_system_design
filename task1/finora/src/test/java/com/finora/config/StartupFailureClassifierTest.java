package com.finora.config;

import org.junit.jupiter.api.Test;

import javax.net.ssl.SSLHandshakeException;
import java.net.ConnectException;
import java.net.SocketTimeoutException;
import java.net.UnknownHostException;
import java.sql.SQLException;

import static org.junit.jupiter.api.Assertions.*;

class StartupFailureClassifierTest {

    private static RuntimeException wrap(Throwable cause) {
        return new RuntimeException("Error creating bean with name 'entityManagerFactory'",
                new RuntimeException("Unable to determine Dialect without JDBC metadata", cause));
    }

    @Test
    void authFailureIsCategorisedWithoutCredentials() {
        var failure = wrap(new SQLException(
                "FATAL: password authentication failed for user \"someuser\"", "28P01"));
        var result = StartupFailureClassifier.classify(failure);
        assertEquals(StartupFailureClassifier.Category.AUTH, result.category());
        assertTrue(result.userMessage().contains("could not sign in to the database"));
        assertFalse(result.userMessage().contains("DATABASE_URL"));
        assertFalse(result.userMessage().contains("someuser"));
        assertTrue(result.logLine().contains("[AUTH]"));
        assertTrue(StartupFailureClassifier.safeCauseChain(failure).contains("SQLState 28P01"));
    }

    @Test
    void connectionFailuresAreCategorised() {
        assertEquals(StartupFailureClassifier.Category.CONNECTION,
                StartupFailureClassifier.classify(wrap(new UnknownHostException("db.prisma.io"))).category());
        assertEquals(StartupFailureClassifier.Category.CONNECTION,
                StartupFailureClassifier.classify(wrap(new ConnectException("Connection refused"))).category());
        assertEquals(StartupFailureClassifier.Category.CONNECTION,
                StartupFailureClassifier.classify(wrap(new SocketTimeoutException("timed out"))).category());
        assertEquals(StartupFailureClassifier.Category.CONNECTION,
                StartupFailureClassifier.classify(wrap(
                        new SQLException("The connection attempt failed.", "08001"))).category());
        // Paused / still-starting database.
        assertEquals(StartupFailureClassifier.Category.CONNECTION,
                StartupFailureClassifier.classify(wrap(
                        new SQLException("the database system is starting up", "57P03"))).category());
    }

    @Test
    void sslFailureIsCategorised() {
        var result = StartupFailureClassifier.classify(
                wrap(new SSLHandshakeException("PKIX path building failed")));
        assertEquals(StartupFailureClassifier.Category.SSL, result.category());
        assertTrue(result.userMessage().contains("secure connection"));
        assertFalse(result.userMessage().contains("sslmode"));
    }

    @Test
    void configErrorMessagePassesThroughRedacted() {
        var failure = new RuntimeException("startup failed",
                new IllegalArgumentException("The database connection in the app configuration "
                        + "is the wrong type and Finora cannot use it."));
        var result = StartupFailureClassifier.classify(failure);
        assertEquals(StartupFailureClassifier.Category.CONFIG, result.category());
        assertTrue(result.userMessage().contains("wrong type"));
        assertFalse(result.userMessage().contains("Prisma"));

        assertEquals("postgres://***:***@db.prisma.io/postgres",
                StartupFailureClassifier.redact("postgres://user:s3cret@db.prisma.io/postgres"));
    }

    @Test
    void migrationFailureIsCategorisedButAuthWinsWhenWrappedByFlyway() {
        var migration = new RuntimeException("Flyway migration failed: checksum mismatch");
        assertEquals(StartupFailureClassifier.Category.MIGRATION,
                StartupFailureClassifier.classify(migration).category());

        var flywayAuth = new RuntimeException("Flyway failed to initialize",
                new SQLException("password authentication failed", "28P01"));
        assertEquals(StartupFailureClassifier.Category.AUTH,
                StartupFailureClassifier.classify(flywayAuth).category());
    }

    @Test
    void unknownFailureShowsGenericMessage() {
        var result = StartupFailureClassifier.classify(new RuntimeException("something else broke"));
        assertEquals(StartupFailureClassifier.Category.UNKNOWN, result.category());
        assertTrue(result.userMessage().contains("Finora could not start"));
        assertTrue(result.userMessage().contains("Never share"));
    }
}
