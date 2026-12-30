package com.finora;

import com.finora.domain.*;
import com.finora.exception.BankingException;
import com.finora.service.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIf;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import java.math.BigDecimal;
import java.time.*;

import static com.finora.domain.TransactionType.*;
import static org.junit.jupiter.api.Assertions.*;

/** End-to-end coverage of the banking-app upgrade against real PostgreSQL + Flyway V1+V2. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE, properties = "finora.seed-demo=false")
@EnabledIf("databaseAvailable")
class BankingUpgradeIntegrationTest extends DatabaseTestSupport {
    @TestConfiguration
    static class FixedTime {
        @Bean @Primary Clock testClock() {
            return Clock.fixed(Instant.parse("2026-07-10T10:30:00Z"), ZoneOffset.UTC);
        }
    }

    @Autowired AccountService accounts;
    @Autowired TransactionService transactions;
    @Autowired PaymentService payments;
    @Autowired ScheduledPaymentService scheduled;
    @Autowired CardService cards;
    @Autowired GoalService goals;
    @Autowired LoanService loans;
    @Autowired LedgerService ledgerService;
    @Autowired NotificationService notifications;
    @Autowired ReportService reports;

    private Account funded(AccountType type, String holder, String amount) {
        Account account = accounts.create(type, holder);
        transactions.submit(account.getId(), 0, DEPOSIT, new BigDecimal(amount), "Opening");
        return accounts.get(account.getId());
    }

    @Test void transferIsAtomicAndRespectsPolicies() {
        Account from = funded(AccountType.SAVINGS, "Transfer From", "5000");
        Account to = funded(AccountType.CHECKING, "Transfer To", "1000");
        var result = payments.transfer(from.getId(), to.getId(), new BigDecimal("1200"), "Rent share");
        assertEquals(new BigDecimal("3800.00"), accounts.get(from.getId()).getBalance());
        assertEquals(new BigDecimal("2200.00"), accounts.get(to.getId()).getBalance());
        assertEquals(result.debit().getReferenceId(), result.credit().getReferenceId());
        assertEquals(TRANSFER_OUT, result.debit().getType());
        assertEquals(TRANSFER_IN, result.credit().getType());
        // Savings minimum (500) blocks an over-transfer; nothing moves.
        assertThrows(BankingException.class,
                () -> payments.transfer(from.getId(), to.getId(), new BigDecimal("3301"), ""));
        assertThrows(BankingException.class,
                () -> payments.transfer(from.getId(), from.getId(), BigDecimal.ONE, ""));
        // Frozen destination rolls the whole transfer back.
        accounts.freeze(to.getId());
        assertThrows(BankingException.class,
                () -> payments.transfer(from.getId(), to.getId(), BigDecimal.TEN, ""));
        assertEquals(new BigDecimal("3800.00"), accounts.get(from.getId()).getBalance());
        accounts.unfreeze(to.getId());
    }

    @Test void beneficiaryBillPaymentAndRemoval() {
        Account from = funded(AccountType.CHECKING, "Bill Payer", "10000");
        var biller = payments.addBeneficiary("Home electricity", BeneficiaryType.BILLER,
                "Demo Electric", "DEMO-BILL-4821");
        var entry = payments.payBeneficiary(from.getId(), biller.getId(),
                new BigDecimal("1450.50"), "Electricity", "July bill");
        assertEquals(BILL_PAYMENT, entry.getType());
        assertEquals("Electricity", entry.getCategory());
        assertTrue(entry.getDescription().contains("••••4821"));
        assertEquals(new BigDecimal("8549.50"), accounts.get(from.getId()).getBalance());
        payments.deactivateBeneficiary(biller.getId());
        assertThrows(BankingException.class, () -> payments.payBeneficiary(
                from.getId(), biller.getId(), BigDecimal.ONE, "Electricity", ""));
        assertEquals(new BigDecimal("8549.50"), accounts.get(from.getId()).getBalance());
    }

    @Test void scheduledPaymentsRunCancelAndStayDueOnFailure() {
        Account from = funded(AccountType.CHECKING, "Scheduler", "3000");
        Account to = funded(AccountType.SAVINGS, "Schedule Target", "1000");
        var due = scheduled.create(from.getId(), to.getId(), null, new BigDecimal("500"),
                "Weekly saving", "Transfer", PaymentFrequency.WEEKLY, LocalDate.of(2026, 7, 10), null);
        var future = scheduled.create(from.getId(), to.getId(), null, new BigDecimal("100"),
                "Later", "Transfer", PaymentFrequency.MONTHLY, LocalDate.of(2026, 8, 1), null);
        var result = scheduled.processDue();
        assertEquals(1, result.processed());
        assertEquals(0, result.failed());
        assertEquals(new BigDecimal("2500.00"), accounts.get(from.getId()).getBalance());
        assertEquals(new BigDecimal("1500.00"), accounts.get(to.getId()).getBalance());
        assertEquals(LocalDate.of(2026, 7, 17), scheduled.get(due.getId()).getNextDueDate());
        scheduled.cancel(future.getId());
        assertEquals(ScheduledStatus.CANCELLED, scheduled.get(future.getId()).getStatus());
        // A payment the account cannot afford fails, stays due, and records why.
        var tooBig = scheduled.create(from.getId(), to.getId(), null, new BigDecimal("99999"),
                "Too big", "Transfer", PaymentFrequency.WEEKLY, LocalDate.of(2026, 7, 10), null);
        var failed = scheduled.processDue();
        assertEquals(0, failed.processed());
        assertEquals(1, failed.failed());
        var after = scheduled.get(tooBig.getId());
        assertEquals(ScheduledStatus.ACTIVE, after.getStatus());
        assertEquals(LocalDate.of(2026, 7, 10), after.getNextDueDate());
        assertNotNull(after.getLastError());
        assertEquals(new BigDecimal("2500.00"), accounts.get(from.getId()).getBalance());
        scheduled.cancel(tooBig.getId());
    }

    @Test void cardLifecycleAndPurchaseControls() {
        Account account = funded(AccountType.CHECKING, "Card Holder", "8000");
        var card = cards.issue(account.getId(), new BigDecimal("2000"));
        assertEquals(CardStatus.INACTIVE, card.getStatus());
        assertThrows(BankingException.class,
                () -> cards.purchase(card.getId(), BigDecimal.ONE, "Demo Store"));
        cards.activate(card.getId());
        assertThrows(BankingException.class, () -> cards.activate(card.getId()));
        var entry = cards.purchase(card.getId(), new BigDecimal("750"), "Demo Store");
        assertEquals(CARD_PAYMENT, entry.getType());
        assertEquals(new BigDecimal("7250.00"), accounts.get(account.getId()).getBalance());
        assertThrows(BankingException.class,
                () -> cards.purchase(card.getId(), new BigDecimal("1251"), "Demo Store"));
        cards.freeze(card.getId());
        assertThrows(BankingException.class,
                () -> cards.purchase(card.getId(), BigDecimal.ONE, "Demo Store"));
        cards.unfreeze(card.getId());
        cards.setDailyLimit(card.getId(), new BigDecimal("1800"));
        cards.purchase(card.getId(), new BigDecimal("1000"), "Demo Store");
        assertEquals(new BigDecimal("6250.00"), accounts.get(account.getId()).getBalance());
        cards.block(card.getId());
        assertThrows(BankingException.class,
                () -> cards.purchase(card.getId(), BigDecimal.ONE, "Demo Store"));
        cards.unblock(card.getId());
        assertThrows(BankingException.class, () -> cards.unblock(card.getId()));
        cards.purchase(card.getId(), BigDecimal.ONE, "Demo Store");
        assertEquals(new BigDecimal("6249.00"), accounts.get(account.getId()).getBalance());
    }

    @Test void dailyLimitCappedAtQuarterOfBalance() {
        Account account = funded(AccountType.CHECKING, "Limit Cap", "4000");
        // Exactly 25% of the balance is allowed; anything above is rejected
        // with the maximum named in the message.
        var tooHigh = assertThrows(BankingException.class,
                () -> cards.issue(account.getId(), new BigDecimal("1000.01")));
        assertTrue(tooHigh.getMessage().contains("25%"), tooHigh.getMessage());
        assertTrue(tooHigh.getMessage().contains("1,000.00"), tooHigh.getMessage());
        var card = cards.issue(account.getId(), new BigDecimal("1000"));
        assertEquals(new BigDecimal("1000.00"), card.getDailyLimit());
        cards.activate(card.getId());
        assertThrows(BankingException.class,
                () -> cards.setDailyLimit(card.getId(), new BigDecimal("1000.01")));
        cards.setDailyLimit(card.getId(), new BigDecimal("1000"));
        assertEquals(new BigDecimal("1000.00"), cards.get(card.getId()).getDailyLimit());
        // Zero / very low balance: deposit first, no card limit is possible.
        Account empty = accounts.create(AccountType.CHECKING, "No Balance");
        var noBalance = assertThrows(BankingException.class,
                () -> cards.issue(empty.getId(), new BigDecimal("0.01")));
        assertTrue(noBalance.getMessage().contains("Deposit money first"), noBalance.getMessage());
        Account tiny = funded(AccountType.CHECKING, "Tiny Balance", "0.03");
        assertThrows(BankingException.class,
                () -> cards.issue(tiny.getId(), new BigDecimal("0.01")));
    }

    @Test void goalContributeWithdrawAndCloseGuard() {
        Account account = funded(AccountType.SAVINGS, "Goal Saver", "20000");
        var goal = goals.create(account.getId(), "Laptop fund", new BigDecimal("5000"), null);
        goals.contribute(goal.getId(), new BigDecimal("2000"));
        assertEquals(new BigDecimal("18000.00"), accounts.get(account.getId()).getBalance());
        assertEquals(new BigDecimal("2000.00"), goals.get(goal.getId()).getSavedAmount());
        goals.withdraw(goal.getId(), new BigDecimal("500"));
        assertEquals(new BigDecimal("18500.00"), accounts.get(account.getId()).getBalance());
        assertThrows(BankingException.class,
                () -> goals.withdraw(goal.getId(), new BigDecimal("1501")));
    }

    @Test void loanEligibilityDisbursementAndRepayment() {
        Account account = funded(AccountType.CHECKING, "Borrower", "10000");
        assertThrows(BankingException.class,
                () -> loans.apply(account.getId(), new BigDecimal("60000"), 12));
        var loan = loans.apply(account.getId(), new BigDecimal("30000"), 12);
        assertEquals(new BigDecimal("40000.00"), accounts.get(account.getId()).getBalance());
        assertEquals(new BigDecimal("2725.00"), loan.getMonthlyPayment());
        assertEquals(new BigDecimal("32700.00"), loan.getOutstanding());
        assertThrows(BankingException.class,
                () -> loans.apply(account.getId(), new BigDecimal("5000"), 6));
        loans.repay(loan.getId(), loan.getMonthlyPayment());
        assertEquals(new BigDecimal("37275.00"), accounts.get(account.getId()).getBalance());
        assertEquals(new BigDecimal("29975.00"), loans.get(loan.getId()).getOutstanding());
        assertThrows(BankingException.class,
                () -> loans.repay(loan.getId(), new BigDecimal("29976")));
        loans.repay(loan.getId(), new BigDecimal("29975"));
        assertEquals(LoanStatus.PAID_OFF, loans.get(loan.getId()).getStatus());
        assertEquals(new BigDecimal("7300.00"), accounts.get(account.getId()).getBalance());
    }

    @Test void reversalPostsCompensatingEntriesOnly() {
        Account account = funded(AccountType.CHECKING, "Reversal Demo", "4000");
        var deposit = ledgerService.history(account.getId(), DEPOSIT, null, null, 0, 1)
                .getContent().getFirst();
        var reversals = ledgerService.reverse(deposit.getId(), "Wrong amount");
        assertEquals(1, reversals.size());
        assertEquals(REVERSAL_DEBIT, reversals.getFirst().getType());
        assertEquals(deposit.getId(), reversals.getFirst().getReversalOfId());
        assertEquals(Money.ZERO, accounts.get(account.getId()).getBalance());
        // Original entry is untouched and cannot be reversed twice.
        assertThrows(BankingException.class, () -> ledgerService.reverse(deposit.getId(), "again"));
        assertThrows(BankingException.class,
                () -> ledgerService.reverse(reversals.getFirst().getId(), "reverse the reversal"));
        // Transfer reversal moves both sides back.
        Account other = funded(AccountType.CHECKING, "Reversal Other", "1000");
        transactions.submit(account.getId(), accounts.get(account.getId()).getVersion(),
                DEPOSIT, new BigDecimal("2000"), "Top up");
        var transfer = payments.transfer(account.getId(), other.getId(), new BigDecimal("600"), "Mistake");
        var pair = ledgerService.reverse(transfer.debit().getId(), "Sent to wrong account");
        assertEquals(2, pair.size());
        assertEquals(new BigDecimal("2000.00"), accounts.get(account.getId()).getBalance());
        assertEquals(new BigDecimal("1000.00"), accounts.get(other.getId()).getBalance());
    }

    @Test void accountStatusManagementAndStatementExport() {
        Account account = accounts.create(AccountType.CHECKING, "Status Demo");
        accounts.freeze(account.getId());
        assertThrows(BankingException.class, () -> transactions.submit(
                account.getId(), accounts.get(account.getId()).getVersion(), DEPOSIT, BigDecimal.TEN, ""));
        accounts.unfreeze(account.getId());
        transactions.submit(account.getId(), accounts.get(account.getId()).getVersion(),
                DEPOSIT, new BigDecimal("250"), "Opening, with comma");
        assertThrows(BankingException.class, () -> accounts.close(account.getId()));
        String csv = ledgerService.exportCsv(account.getId(), null, null, null);
        assertTrue(csv.startsWith("Date,Account,Type,Category,Description,Amount (BDT),Direction,Balance after (BDT),Reference"));
        assertTrue(csv.contains("\"Opening, with comma\""));
        assertTrue(csv.contains("250.00"));
        transactions.submit(account.getId(), accounts.get(account.getId()).getVersion(),
                WITHDRAWAL, new BigDecimal("250"), "Empty it");
        accounts.close(account.getId());
        assertEquals(AccountStatus.CLOSED, accounts.get(account.getId()).getStatus());
    }

    @Test void notificationsAndCategorySpendingAreRecorded() {
        long unreadBefore = notifications.unreadCount();
        Account account = funded(AccountType.CHECKING, "Alert Demo", "5000");
        var biller = payments.addBeneficiary("Internet", BeneficiaryType.BILLER, "Demo Broadband", "DEMO-NET-9");
        payments.payBeneficiary(account.getId(), biller.getId(), new BigDecimal("999"), "Internet", "");
        assertTrue(notifications.unreadCount() > unreadBefore);
        assertTrue(notifications.recent(20).stream()
                .anyMatch(n -> n.getTitle().equals("Bill paid")));
        notifications.markAllRead();
        assertEquals(0, notifications.unreadCount());
        var categories = reports.summary(6).categorySpending();
        assertTrue(categories.getOrDefault("Internet", Money.ZERO)
                .compareTo(new BigDecimal("999.00")) >= 0);
    }
}
