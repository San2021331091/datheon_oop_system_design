package com.parking.api;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.DockerImageName;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.HashSet;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Runs the real Flyway migrations (common + postgresql) against a PostgreSQL
 * container and checks the smart_parking schema, including the partial unique
 * indexes that guard one active ticket per vehicle/slot. Skipped cleanly when
 * Docker is not available.
 */
@Testcontainers(disabledWithoutDocker = true)
class PostgresContainerMigrationTest {

    @Container
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>(
            DockerImageName.parse("postgres:16-alpine"))
            .withDatabaseName("parking_test")
            .withUsername("parking")
            .withPassword("parking");

    @Test
    void flywayMigrationsCreateSmartParkingSchema() throws Exception {
        Flyway flyway = Flyway.configure()
                .dataSource(postgres.getJdbcUrl(), postgres.getUsername(), postgres.getPassword())
                .locations("classpath:db/migration/common", "classpath:db/migration/postgresql")
                .schemas("smart_parking")
                .defaultSchema("smart_parking")
                .createSchemas(true)
                .load();

        var result = flyway.migrate();
        assertThat(result.success).isTrue();
        assertThat(result.migrationsExecuted).isEqualTo(2);

        try (Connection connection = DriverManager.getConnection(
                postgres.getJdbcUrl(), postgres.getUsername(), postgres.getPassword())) {
            Set<String> tables = new HashSet<>();
            try (PreparedStatement statement = connection.prepareStatement(
                    "select table_name from information_schema.tables where table_schema = 'smart_parking'");
                 ResultSet rows = statement.executeQuery()) {
                while (rows.next()) {
                    tables.add(rows.getString(1));
                }
            }
            assertThat(tables).contains("parking_lot", "parking_floor", "parking_slot", "vehicle",
                    "parking_ticket", "payment", "pricing_rule", "app_setting", "ticket_counter");

            Set<String> indexes = new HashSet<>();
            try (PreparedStatement statement = connection.prepareStatement(
                    "select indexname from pg_indexes where schemaname = 'smart_parking'");
                 ResultSet rows = statement.executeQuery()) {
                while (rows.next()) {
                    indexes.add(rows.getString(1));
                }
            }
            assertThat(indexes).contains("uq_one_active_ticket_per_vehicle",
                    "uq_one_active_ticket_per_slot");
        }
    }
}
