package com.finora.config;

import org.springframework.beans.factory.config.BeanFactoryPostProcessor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;

/**
 * Fails startup with plain instructions (instead of a raw datasource stack
 * trace) when no Prisma Postgres connection string was configured.
 * Integration tests inject {@code spring.datasource.url} directly, so the
 * check passes there.
 */
@Configuration
public class DatabaseConfig {

    @Bean
    static BeanFactoryPostProcessor databaseConfiguredCheck(Environment environment) {
        return new BeanFactoryPostProcessor() {
            @Override
            public void postProcessBeanFactory(
                    org.springframework.beans.factory.config.ConfigurableListableBeanFactory beanFactory) {
                boolean missing = environment.getProperty(
                        DatabaseEnvironmentPostProcessor.MISSING_FLAG, Boolean.class, false);
                String url = environment.getProperty("spring.datasource.url");
                if (missing && (url == null || url.isBlank())) {
                    throw new IllegalStateException(DatabaseEnvironmentPostProcessor.FRIENDLY_MESSAGE);
                }
            }
        };
    }
}
