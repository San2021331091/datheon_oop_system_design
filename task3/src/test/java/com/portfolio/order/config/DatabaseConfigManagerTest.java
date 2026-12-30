package com.portfolio.order.config;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class DatabaseConfigManagerTest {
    @Test
    void returnsTheSameSingletonInstance() {
        DatabaseConfigManager first = DatabaseConfigManager.getInstance();
        DatabaseConfigManager second = DatabaseConfigManager.getInstance();

        assertThat(first).isSameAs(second);
        assertThat(first.getUrl()).isNotBlank();
    }
}
