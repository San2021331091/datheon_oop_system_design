package com.finora;

import com.finora.domain.*;
import com.finora.exception.BankingException;
import com.finora.repository.*;
import com.finora.service.*;
import jakarta.persistence.EntityManagerFactory;
import jakarta.persistence.OptimisticLockException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIf;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.flywaydb.core.Flyway;
import java.math.BigDecimal;
import java.time.*;

import static com.finora.domain.TransactionType.*;
import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE, properties = "finora.seed-demo=true")
@EnabledIf("databaseAvailable")
class BankingIntegrationTest extends DatabaseTestSupport {
    @TestConfiguration
    static class FixedTime {
        @Bean @Primary Clock testClock() {
            return Clock.fixed(Instant.parse("2026-07-10T10:30:00Z"), ZoneOffset.UTC);
        }
    }

    @Autowired AccountService accounts;
    @Autowired TransactionService transactions;
    @Autowired MonthlyProcessingService monthly;
    @Autowired LedgerService history;
    @Autowired ReportService reports;
    @Autowired LedgerRepository ledger;
    @Autowired AccountRepository repository;
    @Autowired EntityManagerFactory factory;
    @Autowired DemoSeeder seed;
    @Autowired JdbcTemplate jdbc;
    @Autowired Flyway flyway;

    @Test void postgresForbidsRewritingOrDeletingHistory() {
        Account account = accounts.create(AccountType.CHECKING, "History Demo");
        var posted = transactions.submit(account.getId(), 0, DEPOSIT, BigDecimal.ONE, "Original");
        String schema = flyway.getConfiguration().getDefaultSchema();
        String table = (schema == null ? "public" : schema) + ".ledger_transactions";
        assertThrows(DataAccessException.class,
                () -> jdbc.update("update " + table + " set amount = 2 where id = ?", posted.getId()));
        assertThrows(DataAccessException.class,
                () -> jdbc.update("delete from " + table + " where id = ?", posted.getId()));
        var unchanged = history.history(account.getId(), null, null, null, 0, 1).getContent().getFirst();
        assertEquals(new BigDecimal("1.00"), unchanged.getAmount());
    }

    @Test void persistenceHistoryFiltersAndRejectedOperation() {
        Account account = accounts.create(AccountType.SAVINGS, "Fictional Holder");
        long id = account.getId();
        var posting = transactions.submit(id, 0, DEPOSIT, new BigDecimal("800"), "Opening");
        assertEquals(LocalDateTime.of(2026, 7, 10, 10, 30), posting.getPostedAt());
        assertEquals(new BigDecimal("800.00"), posting.getBalanceAfter());
        assertThrows(BankingException.class, () -> transactions.submit(id, 1, WITHDRAWAL, new BigDecimal("301"), ""));
        transactions.submit(id, 1, WITHDRAWAL, new BigDecimal("300"), "");
        assertEquals(new BigDecimal("500.00"), accounts.get(id).getBalance());
        assertEquals(2, history.history(id, null, null, null, 0, 1).getTotalElements());
        var day = LocalDate.of(2026, 7, 10);
        assertEquals(1, history.history(id, WITHDRAWAL, day, day, 0, 5).getTotalElements());
        assertTrue(history.history(id, null, day.plusDays(1), null, 0, 5).isEmpty());
        assertEquals(posting.getId(), history.history(id, null, null, null, 1, 1).getContent().getFirst().getId());
    }

    @Test void databaseRejectedLedgerInsertRollsBackDeposit() {
        Account account = accounts.create(AccountType.CHECKING, "Rollback Demo");
        long before = ledger.count();
        // PostgreSQL rejects NUL in a varchar, forcing a real failure during INSERT.
        assertThrows(DataAccessException.class, () -> transactions.submit(account.getId(), 0, DEPOSIT,
                BigDecimal.TEN, "invalid" + (char) 0));
        assertEquals(Money.ZERO, accounts.get(account.getId()).getBalance());
        assertEquals(before, ledger.count());
    }

    @Test void processingIsPerAccountVersionedAndOncePerMonth() {
        long id = accounts.create(AccountType.HIGH_YIELD, "Yield Demo").getId();
        var outdated = monthly.preview(id);
        transactions.submit(id, 0, DEPOSIT, new BigDecimal("12000"), "");
        assertThrows(BankingException.class, () -> monthly.process(outdated));
        var quote = monthly.preview(id);
        var entry = monthly.process(quote).getFirst();
        assertEquals(INTEREST, entry.getType());
        assertEquals(new BigDecimal("65.00"), entry.getAmount());
        assertEquals(quote.resultingBalance(), accounts.get(id).getBalance());
        assertThrows(BankingException.class, () -> monthly.process(quote));
        var checking = accounts.create(AccountType.CHECKING, "Checking Demo");
        var fee = monthly.process(monthly.preview(checking.getId())).getFirst();
        assertEquals(FEE, fee.getType());
        assertEquals(new BigDecimal("-25.00"), fee.getBalanceAfter());
        var savings = accounts.create(AccountType.SAVINGS, "Empty Demo");
        assertTrue(monthly.process(monthly.preview(savings.getId())).isEmpty());
        assertThrows(BankingException.class, () -> monthly.preview(savings.getId()));
    }

    @Test void optimisticConflictDoesNotOverwriteTheWinningBalance() {
        long id = accounts.create(AccountType.CHECKING, "Concurrent Demo").getId();
        try (var stale = factory.createEntityManager()) {
            stale.getTransaction().begin();
            try {
                Account loaded = stale.find(Account.class, id);
                transactions.submit(id, 0, DEPOSIT, BigDecimal.TEN, "Committed");
                loaded.deposit(BigDecimal.ONE);
                assertThrows(OptimisticLockException.class, stale::flush);
            } finally {
                stale.getTransaction().rollback();
            }
        }
        assertEquals(new BigDecimal("10.00"), accounts.get(id).getBalance());
    }

    @Test void demoSeedIsRepeatableAndSummariesReconcile() {
        long count = repository.count();
        seed.run(null);
        assertEquals(count, repository.count());
        var report = reports.summary(6);
        assertTrue(count >= 3);
        assertEquals(6, report.balances().size());
        assertEquals(new BigDecimal("118835.00"), report.balances().get(YearMonth.of(2026, 2)));
        assertEquals(report.balance(), report.balances().get(YearMonth.of(2026, 7)));
        var totals = report.totals();
        var signedTotal = totals.entrySet().stream()
                .map(e -> e.getKey().isCredit() ? e.getValue() : e.getValue().negate())
                .reduce(Money.ZERO, BigDecimal::add);
        assertEquals(report.balance(), signedTotal);
        assertEquals(5, report.recent().size());
    }
}
