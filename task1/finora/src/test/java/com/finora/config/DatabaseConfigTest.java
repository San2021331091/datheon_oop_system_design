package com.finora.config;

import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;

import static org.junit.jupiter.api.Assertions.*;

class DatabaseConfigTest {

    @Test
    void parsesPooledPrismaUrl() {
        var parsed = PostgresConnectionString.parse(
                "postgres://finora_user:s3cret@pooled.db.prisma.io:5432/postgres?sslmode=require", "public");
        assertEquals("pooled.db.prisma.io", parsed.host());
        assertTrue(parsed.pooled());
        assertTrue(parsed.isPrisma());
        assertEquals("database", parsed.providerLabel());
        assertEquals("finora_user", parsed.username());
        assertEquals("s3cret", parsed.password());
        assertTrue(parsed.jdbcUrl().startsWith("jdbc:postgresql://pooled.db.prisma.io:5432/postgres?"));
        assertTrue(parsed.jdbcUrl().contains("sslmode=require"));
        assertTrue(parsed.jdbcUrl().contains("prepareThreshold=0"));
        assertTrue(parsed.jdbcUrl().contains("currentSchema=public"));
        assertFalse(parsed.jdbcUrl().contains("s3cret"));
    }

    @Test
    void parsesDirectPrismaUrlAndAddsSslMode() {
        var parsed = PostgresConnectionString.parse(
                "postgresql://finora_user:s3cret@db.prisma.io/postgres", "public");
        assertEquals("db.prisma.io", parsed.host());
        assertFalse(parsed.pooled());
        assertTrue(parsed.jdbcUrl().contains(":5432/postgres"));
        assertTrue(parsed.jdbcUrl().contains("sslmode=require"));
        assertFalse(parsed.jdbcUrl().contains("prepareThreshold"));
    }

    @Test
    void decodesEncodedPasswordAndKeepsPlusSign() {
        var parsed = PostgresConnectionString.parse(
                "postgres://user:p%40ss%3Aword+plus@db.prisma.io:5432/postgres?sslmode=require", "public");
        assertEquals("p@ss:word+plus", parsed.password());
    }

    @Test
    void schemaFromUrlParameterAndDefault() {
        var fromUrl = PostgresConnectionString.parse(
                "postgres://u:p@db.prisma.io:5432/postgres?sslmode=require&schema=finora", "public");
        assertEquals("finora", fromUrl.schema());
        assertTrue(fromUrl.jdbcUrl().contains("currentSchema=finora"));
        assertFalse(fromUrl.jdbcUrl().contains("schema=finora"));

        var fromDefault = PostgresConnectionString.parse(
                "postgres://u:p@db.prisma.io:5432/postgres?sslmode=require", "finora");
        assertEquals("finora", fromDefault.schema());
    }

    @Test
    void dropsPrismaOrmOnlyParameters() {
        var parsed = PostgresConnectionString.parse(
                "postgres://u:p@pooled.db.prisma.io:5432/postgres?sslmode=require&pgbouncer=true&connection_limit=5",
                "public");
        assertFalse(parsed.jdbcUrl().contains("pgbouncer"));
        assertFalse(parsed.jdbcUrl().contains("connection_limit"));
    }

    @Test
    void rejectsBadStringsAndSchemas() {
        assertThrows(IllegalArgumentException.class,
                () -> PostgresConnectionString.parse("mysql://u:p@host/db", "public"));
        assertThrows(IllegalArgumentException.class,
                () -> PostgresConnectionString.parse("postgres://u:p@db.prisma.io/db", "bad-schema;drop"));
        assertThrows(IllegalArgumentException.class,
                () -> PostgresConnectionString.parse("  ", "public"));
    }

    @Test
    void pooledDatabaseUrlIsConvertedToDirectForRuntimeAndFlyway() {
        var environment = new MockEnvironment()
                .withProperty("DATABASE_URL",
                        "postgres://u:p@pooled.db.prisma.io:5432/postgres?sslmode=require")
                .withProperty("DIRECT_URL",
                        "postgres://u:p@db.prisma.io:5432/postgres?sslmode=require");
        new DatabaseEnvironmentPostProcessor().postProcessEnvironment(environment, null);

        // Single desktop instance: runtime uses the direct twin, not PgBouncer.
        assertTrue(environment.getProperty("spring.datasource.url").contains("://db.prisma.io"));
        assertFalse(environment.getProperty("spring.datasource.url").contains("pooled"));
        assertFalse(environment.getProperty("spring.datasource.url").contains("prepareThreshold"));
        assertTrue(environment.getProperty("spring.flyway.url").contains("://db.prisma.io"));
        assertEquals("u", environment.getProperty("spring.datasource.username"));
        assertEquals("database", environment.getProperty("finora.database.provider"));
        assertEquals("direct", environment.getProperty("finora.database.mode"));
        assertEquals("false", environment.getProperty(DatabaseEnvironmentPostProcessor.MISSING_FLAG));
    }

    @Test
    void flywayDerivesDirectUrlFromPooledDatabaseUrlAndSchemaSettingApplies() {
        var environment = new MockEnvironment()
                .withProperty("DATABASE_URL",
                        "postgres://u:p@pooled.db.prisma.io:5432/postgres?sslmode=require")
                .withProperty("FINORA_DB_SCHEMA", "finora");
        new DatabaseEnvironmentPostProcessor().postProcessEnvironment(environment, null);

        // DATABASE_URL alone is enough: direct twin derived for runtime + Flyway.
        assertTrue(environment.getProperty("spring.datasource.url").contains("://db.prisma.io"));
        assertFalse(environment.getProperty("spring.datasource.url").contains("pooled"));
        assertTrue(environment.getProperty("spring.flyway.url").contains("://db.prisma.io"));
        assertFalse(environment.getProperty("spring.flyway.url").contains("prepareThreshold"));
        assertEquals("finora", environment.getProperty("spring.flyway.default-schema"));
        assertEquals("finora", environment.getProperty("spring.jpa.properties.hibernate.default_schema"));
        assertTrue(environment.getProperty("spring.datasource.url").contains("currentSchema=finora"));
    }

    @Test
    void directDatabaseUrlIsUsedForBothRuntimeAndFlyway() {
        var environment = new MockEnvironment()
                .withProperty("DATABASE_URL",
                        "postgres://u:p@db.prisma.io:5432/postgres?sslmode=require");
        new DatabaseEnvironmentPostProcessor().postProcessEnvironment(environment, null);
        assertEquals(environment.getProperty("spring.datasource.url"),
                environment.getProperty("spring.flyway.url"));
        assertEquals("direct", environment.getProperty("finora.database.mode"));
    }

    @Test
    void jdbcOverrideStillWorksAsLocalFallback() {
        var environment = new MockEnvironment()
                .withProperty("DB_URL", "jdbc:postgresql://localhost:5432/finora_db")
                .withProperty("DB_USERNAME", "finora_user")
                .withProperty("DB_PASSWORD", "local_only");
        new DatabaseEnvironmentPostProcessor().postProcessEnvironment(environment, null);

        assertTrue(environment.getProperty("spring.datasource.url")
                .startsWith("jdbc:postgresql://localhost:5432/finora_db"));
        assertEquals("finora_user", environment.getProperty("spring.datasource.username"));
        assertEquals("database", environment.getProperty("finora.database.provider"));
    }

    @Test
    void missingConfigurationSetsFlagForFriendlyMessage() {
        var environment = new MockEnvironment();
        new DatabaseEnvironmentPostProcessor().postProcessEnvironment(environment, null);
        assertEquals("true", environment.getProperty(DatabaseEnvironmentPostProcessor.MISSING_FLAG));
        assertTrue(DatabaseEnvironmentPostProcessor.FRIENDLY_MESSAGE.contains("not set up yet"));
        assertFalse(DatabaseEnvironmentPostProcessor.FRIENDLY_MESSAGE.contains("DATABASE_URL"));
    }

    @Test
    void quotedDatabaseUrlFromPrismaConsoleCopyParses() {
        // Prisma Console shows DATABASE_URL="postgres://..." and Spring's
        // .env[.properties] import keeps the quotes literal.
        var doubleQuoted = PostgresConnectionString.parse(
                "\"postgres://u:p@pooled.db.prisma.io:5432/postgres?sslmode=require\"", "public");
        assertEquals("pooled.db.prisma.io", doubleQuoted.host());
        assertEquals("u", doubleQuoted.username());

        var singleQuoted = PostgresConnectionString.parse(
                "'postgres://u:p@db.prisma.io:5432/postgres?sslmode=require'", "public");
        assertEquals("db.prisma.io", singleQuoted.host());

        var environment = new MockEnvironment().withProperty("DATABASE_URL",
                "\"postgres://u:p@pooled.db.prisma.io:5432/postgres?sslmode=require\"");
        new DatabaseEnvironmentPostProcessor().postProcessEnvironment(environment, null);
        assertTrue(environment.getProperty("spring.datasource.url").contains("://db.prisma.io"));
        assertEquals("false", environment.getProperty(DatabaseEnvironmentPostProcessor.MISSING_FLAG));
    }

    @Test
    void prismaAccelerateStringIsRejectedWithClearMessage() {
        var error = assertThrows(IllegalArgumentException.class, () ->
                PostgresConnectionString.parse(
                        "prisma+postgres://accelerate.prisma-data.net/?api_key=secret-value", "public"));
        assertTrue(error.getMessage().contains("wrong type"));
        assertFalse(error.getMessage().contains("Prisma"));
        assertFalse(error.getMessage().contains("secret-value"));

        var error2 = assertThrows(IllegalArgumentException.class, () ->
                PostgresConnectionString.parse("prisma://accelerate.prisma-data.net/?api_key=x", "public"));
        assertTrue(error2.getMessage().contains("wrong type"));
    }

    @Test
    void pooledRuntimeOnlyWhenExplicitlyOptedIn() {
        var environment = new MockEnvironment()
                .withProperty("DATABASE_URL",
                        "postgres://u:p@pooled.db.prisma.io:5432/postgres?sslmode=require")
                .withProperty("FINORA_USE_POOLED", "true");
        new DatabaseEnvironmentPostProcessor().postProcessEnvironment(environment, null);
        assertTrue(environment.getProperty("spring.datasource.url").contains("pooled.db.prisma.io"));
        assertTrue(environment.getProperty("spring.datasource.url").contains("prepareThreshold=0"));
        assertTrue(environment.getProperty("spring.flyway.url").contains("://db.prisma.io"));
        assertEquals("pooled", environment.getProperty("finora.database.mode"));
    }
}
