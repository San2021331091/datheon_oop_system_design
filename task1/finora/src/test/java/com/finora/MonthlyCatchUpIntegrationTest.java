package com.finora;

import com.finora.domain.AccountType;
import com.finora.service.AccountService;
import com.finora.service.MonthlyProcessingService;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIf;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.jdbc.core.JdbcTemplate;

import java.math.BigDecimal;
import java.sql.Date;
import java.sql.Timestamp;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.ZoneOffset;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Automatic monthly interest on login: completed months only, compounding,
 * idempotent, frozen accounts skipped, catch-up capped.
 * "Today" is fixed at 10 July 2026, so June 2026 is the last completed month.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE,
        properties = {"finora.seed-demo=false", "spring.application.name=finora-monthly-catchup-test"})
@EnabledIf("databaseAvailable")
class MonthlyCatchUpIntegrationTest extends DatabaseTestSupport {
    @TestConfiguration
    static class FixedTime {
        @Bean @Primary Clock testClock() {
            return Clock.fixed(Instant.parse("2026-07-10T10:30:00Z"), ZoneOffset.UTC);
        }
    }

    @Autowired AccountService accounts;
    @Autowired MonthlyProcessingService monthly;
    @Autowired JdbcTemplate jdbc;
    @Autowired Flyway flyway;

    private String table(String name) {
        String schema = flyway.getConfiguration().getDefaultSchema();
        return (schema == null ? "public" : schema) + "." + name;
    }

    /** Creates an account, then backdates it as if it existed with this balance. */
    private long backdated(AccountType type, String holder, String balance,
                           LocalDateTime createdAt, YearMonth lastProcessed) {
        long id = accounts.create(type, holder).getId();
        jdbc.update("update " + table("accounts")
                        + " set balance = ?, created_at = ?, last_processed_month = ? where id = ?",
                new BigDecimal(balance), Timestamp.valueOf(createdAt),
                lastProcessed == null ? null : Date.valueOf(lastProcessed.atDay(1)), id);
        return id;
    }

    private long entries(long accountId, String descriptionLike) {
        Long count = jdbc.queryForObject("select count(*) from " + table("ledger_transactions")
                + " where account_id = ? and description like ?", Long.class, accountId, descriptionLike);
        return count == null ? 0 : count;
    }

    @Test void catchesUpThreeMissedMonthsCompoundingAndIsIdempotent() {
        monthly.processDueMonths(); // clear anything due from other tests
        long id = backdated(AccountType.SAVINGS, "Catch Up", "100000.00",
                LocalDateTime.of(2026, 3, 15, 9, 0), YearMonth.of(2026, 3));

        var result = monthly.processDueMonths();

        // Apr 333.33, May 334.44, Jun 335.56 (4% a year / 12, compounding).
        assertTrue(result.posted());
        assertEquals(new BigDecimal("101003.33"), accounts.get(id).getBalance());
        assertEquals(YearMonth.of(2026, 6), accounts.get(id).getLastProcessedMonth());
        assertEquals(1, entries(id, "Monthly interest · 2026-04"));
        assertEquals(1, entries(id, "Monthly interest · 2026-05"));
        assertEquals(1, entries(id, "Monthly interest · 2026-06"));
        assertEquals(0, entries(id, "Monthly interest · 2026-07"));

        // Reopening the app in the same month posts nothing twice.
        monthly.processDueMonths();
        assertEquals(new BigDecimal("101003.33"), accounts.get(id).getBalance());
        assertEquals(3, entries(id, "Monthly interest · %"));
    }

    @Test void currentIncompleteMonthAndNewAccountAreNotProcessed() {
        monthly.processDueMonths();
        long current = backdated(AccountType.SAVINGS, "Already Current", "50000.00",
                LocalDateTime.of(2026, 3, 1, 9, 0), YearMonth.of(2026, 6));
        long fresh = accounts.create(AccountType.SAVINGS, "Opened This Month").getId();

        monthly.processDueMonths();

        assertEquals(new BigDecimal("50000.00"), accounts.get(current).getBalance());
        assertEquals(YearMonth.of(2026, 6), accounts.get(current).getLastProcessedMonth());
        assertNull(accounts.get(fresh).getLastProcessedMonth());
    }

    @Test void frozenAccountIsSkipped() {
        monthly.processDueMonths();
        long id = backdated(AccountType.SAVINGS, "Frozen Saver", "80000.00",
                LocalDateTime.of(2026, 3, 1, 9, 0), YearMonth.of(2026, 3));
        accounts.freeze(id);

        monthly.processDueMonths();

        assertEquals(new BigDecimal("80000.00"), accounts.get(id).getBalance());
        assertEquals(YearMonth.of(2026, 3), accounts.get(id).getLastProcessedMonth());
        assertEquals(0, entries(id, "Monthly interest · %"));
    }

    @Test void checkingFeeIsDeductedForEachMissedMonth() {
        monthly.processDueMonths();
        long id = backdated(AccountType.CHECKING, "Fee Payer", "1000.00",
                LocalDateTime.of(2026, 4, 1, 9, 0), YearMonth.of(2026, 4));

        monthly.processDueMonths();

        // May and June maintenance fees, ৳25 each, no interest on checking.
        assertEquals(new BigDecimal("950.00"), accounts.get(id).getBalance());
        assertEquals(2, entries(id, "Maintenance fee · %"));
        assertEquals(YearMonth.of(2026, 6), accounts.get(id).getLastProcessedMonth());
    }

    @Test void highYieldQualifyingBalanceAppliesPerMonth() {
        monthly.processDueMonths();
        long below = backdated(AccountType.HIGH_YIELD, "Below Threshold", "9900.00",
                LocalDateTime.of(2026, 5, 1, 9, 0), YearMonth.of(2026, 5));
        long above = backdated(AccountType.HIGH_YIELD, "Above Threshold", "12000.00",
                LocalDateTime.of(2026, 5, 1, 9, 0), YearMonth.of(2026, 5));

        monthly.processDueMonths();

        // June: below ৳10,000 earns nothing but is marked processed;
        // ৳12,000 at 6.5% a year / 12 earns ৳65.00.
        assertEquals(new BigDecimal("9900.00"), accounts.get(below).getBalance());
        assertEquals(YearMonth.of(2026, 6), accounts.get(below).getLastProcessedMonth());
        assertEquals(new BigDecimal("12065.00"), accounts.get(above).getBalance());
        assertEquals(1, entries(above, "Monthly interest · 2026-06"));
    }

    @Test void catchUpIsCappedPerLoginAndContinuesNextTime() {
        monthly.processDueMonths();
        // Opened Jan 2023, never processed: 42 completed months are due.
        long id = backdated(AccountType.SAVINGS, "Long Absent", "10000.00",
                LocalDateTime.of(2023, 1, 15, 9, 0), null);

        monthly.processDueMonths();
        assertEquals(MonthlyProcessingService.MAX_CATCH_UP_MONTHS,
                entries(id, "Monthly interest · %"));
        assertEquals(YearMonth.of(2024, 12), accounts.get(id).getLastProcessedMonth());

        monthly.processDueMonths();
        assertEquals(42, entries(id, "Monthly interest · %"));
        assertEquals(YearMonth.of(2026, 6), accounts.get(id).getLastProcessedMonth());
        assertTrue(accounts.get(id).getBalance().compareTo(new BigDecimal("10000.00")) > 0);
    }
}
