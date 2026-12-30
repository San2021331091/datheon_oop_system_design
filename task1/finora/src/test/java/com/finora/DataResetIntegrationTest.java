package com.finora;

import com.finora.domain.AccountType;
import com.finora.domain.TransactionType;
import com.finora.exception.BankingException;
import com.finora.repository.*;
import com.finora.service.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIf;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import org.springframework.core.env.Environment;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.flywaydb.core.Flyway;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE,
        properties = {"finora.seed-demo=true", "spring.application.name=finora-reset-test"})
@EnabledIf("databaseAvailable")
class DataResetIntegrationTest extends DatabaseTestSupport {
    private static final String PASSWORD = "Correct-Horse9";

    @Autowired DataResetService reset;
    @Autowired AuthService auth;
    @Autowired AccountService accounts;
    @Autowired TransactionService transactions;
    @Autowired AccountRepository accountRepo;
    @Autowired LedgerRepository ledgerRepo;
    @Autowired BankCardRepository cardRepo;
    @Autowired SavingsGoalRepository goalRepo;
    @Autowired LoanRepository loanRepo;
    @Autowired ScheduledPaymentRepository scheduledRepo;
    @Autowired BeneficiaryRepository beneficiaryRepo;
    @Autowired NotificationRepository notificationRepo;
    @Autowired AppUserRepository userRepo;
    @Autowired JdbcTemplate jdbc;
    @Autowired Flyway flyway;

    @Test void wipeRemovesBankingDataButKeepsAdmin() {
        auth.createAdmin("vibe", PASSWORD, PASSWORD);
        assertTrue(accountRepo.count() > 0, "demo accounts seeded");
        assertTrue(ledgerRepo.count() > 0, "demo ledger seeded");

        // Wrong confirmation and non-admin actor delete nothing.
        assertThrows(BankingException.class,
                () -> reset.removeAllBankingData("vibe", "delete"));
        assertThrows(BankingException.class,
                () -> reset.removeAllBankingData("nobody", "DELETE"));
        assertTrue(accountRepo.count() > 0);

        var result = reset.removeAllBankingData("vibe", "DELETE");
        assertTrue(result.accounts() > 0 && result.ledgerEntries() > 0);
        assertEquals(0, accountRepo.count());
        assertEquals(0, ledgerRepo.count());
        assertEquals(0, cardRepo.count());
        assertEquals(0, goalRepo.count());
        assertEquals(0, loanRepo.count());
        assertEquals(0, scheduledRepo.count());
        assertEquals(0, beneficiaryRepo.count());
        assertEquals(0, notificationRepo.count());

        // Admin kept and can still log in.
        assertEquals(1, userRepo.count());
        assertEquals("vibe", auth.login("vibe", PASSWORD).username());

        // Append-only protection still active for normal operations.
        var account = accounts.create(AccountType.CHECKING, "Fresh Start");
        var posted = transactions.submit(account.getId(), 0,
                TransactionType.DEPOSIT, BigDecimal.TEN, "Opening");
        String configured = flyway.getConfiguration().getDefaultSchema();
        final String schema = configured == null ? "public" : configured;
        assertThrows(DataAccessException.class, () -> jdbc.update(
                "delete from \"" + schema + "\".ledger_transactions where id = ?",
                posted.getId()));
    }
}

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE,
        properties = "spring.application.name=finora-seeding-default-test")
@EnabledIf("databaseAvailable")
class DemoSeedingDefaultTest extends DatabaseTestSupport {
    @Autowired Environment environment;
    @Autowired ApplicationContext context;
    @Autowired AccountRepository accountRepo;

    @Test void demoSeedingIsOffByDefault() {
        assertEquals(Boolean.FALSE,
                environment.getProperty("finora.seed-demo", Boolean.class));
        assertTrue(context.getBeansOfType(DemoSeeder.class).isEmpty());
        assertEquals(0, accountRepo.count());
    }
}
