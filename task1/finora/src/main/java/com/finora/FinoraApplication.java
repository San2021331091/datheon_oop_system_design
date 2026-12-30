package com.finora;

import com.finora.config.Policies;
import com.finora.ui.FinoraDesktop;
import javafx.application.Application;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import java.time.Clock;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

@SpringBootApplication
@EnableConfigurationProperties(Policies.class)
public class FinoraApplication {
    public static void main(String[] args) {
        Application.launch(FinoraDesktop.class, args);
    }

    @Bean Clock clock() { return Clock.systemDefaultZone(); }

    /** Admin passwords are stored only as BCrypt hashes (strength 12). */
    @Bean BCryptPasswordEncoder passwordEncoder() { return new BCryptPasswordEncoder(12); }

    @Bean TransactionTemplate transactionTemplate(PlatformTransactionManager manager) {
        return new TransactionTemplate(manager);
    }

    @Bean(destroyMethod = "close")
    ExecutorService backgroundExecutor() {
        return Executors.newFixedThreadPool(3, Thread.ofPlatform().daemon().name("finora-db-", 1).factory());
    }
}
