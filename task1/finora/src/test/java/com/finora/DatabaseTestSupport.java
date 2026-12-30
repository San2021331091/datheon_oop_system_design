package com.finora;

import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.DockerClientFactory;
import org.testcontainers.containers.PostgreSQLContainer;
import java.util.UUID;

abstract class DatabaseTestSupport {
    private static final String URL = System.getenv("FINORA_TEST_URL");

    static boolean databaseAvailable() {
        return URL != null || DockerClientFactory.instance().isDockerAvailable();
    }

    @DynamicPropertySource
    static void configure(DynamicPropertyRegistry properties) {
        if (URL != null) {
            String schema = "test_" + UUID.randomUUID().toString().replace("-", "");
            properties.add("spring.datasource.url", () -> URL);
            properties.add("spring.datasource.username", () -> System.getenv("FINORA_TEST_USER"));
            properties.add("spring.datasource.password", () -> System.getenv("FINORA_TEST_PASSWORD"));
            properties.add("spring.flyway.default-schema", () -> schema);
            properties.add("spring.jpa.properties.hibernate.default_schema", () -> schema);
        } else {
            var postgres = new PostgreSQLContainer<>("postgres:16");
            postgres.start();
            properties.add("spring.datasource.url", postgres::getJdbcUrl);
            properties.add("spring.datasource.username", postgres::getUsername);
            properties.add("spring.datasource.password", postgres::getPassword);
        }
    }
}
