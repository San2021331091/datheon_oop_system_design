package com.finora.service;

import com.finora.domain.*;
import com.finora.domain.Account.MonthlyQuote;
import com.finora.exception.BankingException;
import com.finora.repository.LedgerRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import java.math.BigDecimal;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

@Service
public class MonthlyProcessingService {
    /** At most this many missed months are caught up in one login. */
    public static final int MAX_CATCH_UP_MONTHS = 24;

    private final AccountService accounts;
    private final LedgerRepository ledger;
    private final NotificationService notifications;
    private final TransactionTemplate transactions;
    private final Clock clock;

    public MonthlyProcessingService(AccountService accounts, LedgerRepository ledger,
                                    NotificationService notifications,
                                    PlatformTransactionManager transactionManager, Clock clock) {
        this.accounts = accounts;
        this.ledger = ledger;
        this.notifications = notifications;
        this.transactions = new TransactionTemplate(transactionManager);
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public MonthlyQuote preview(long accountId) {
        return accounts.get(accountId).preview(YearMonth.now(clock));
    }

    @Transactional
    public List<LedgerTransaction> process(MonthlyQuote confirmed) {
        Account account = accounts.get(confirmed.accountId());
        LocalDateTime time = LocalDateTime.now(clock);
        if (!account.preview(YearMonth.from(time)).equals(confirmed)) {
            throw new BankingException("The preview has changed. Request a new preview.");
        }
        return apply(account, time);
    }

    /**
     * Automatic monthly processing, run once after admin login. Every
     * completed calendar month that has not been processed yet is posted for
     * each active account, oldest first, so interest compounds month by
     * month. The current (incomplete) month is never processed here; it can
     * still be previewed and processed manually on the Monthly Processing
     * screen. Each account-month commits in its own transaction, a failure
     * on one account does not stop the others, and reopening the app in the
     * same month posts nothing twice because every processed month is marked
     * on the account. At most {@link #MAX_CATCH_UP_MONTHS} missed months are
     * caught up per login; any older remainder continues on the next login.
     */
    public CatchUpResult processDueMonths() {
        YearMonth lastCompleted = YearMonth.now(clock).minusMonths(1);
        LocalDateTime time = LocalDateTime.now(clock);
        int accountMonths = 0;
        int accountsAffected = 0;
        int failedAccounts = 0;
        BigDecimal totalInterest = Money.ZERO;
        BigDecimal totalFees = Money.ZERO;
        YearMonth latestMonth = null;

        for (Account account : accounts.list()) {
            if (account.getStatus() != AccountStatus.ACTIVE) continue;
            YearMonth start = account.getLastProcessedMonth() != null
                    ? account.getLastProcessedMonth().plusMonths(1)
                    : YearMonth.from(account.getCreatedAt());
            if (start.isAfter(lastCompleted)) continue;

            boolean postedForAccount = false;
            YearMonth month = start;
            for (int i = 0; i < MAX_CATCH_UP_MONTHS && !month.isAfter(lastCompleted); i++) {
                YearMonth due = month;
                try {
                    List<LedgerTransaction> entries = transactions.execute(status -> {
                        Account fresh = accounts.get(account.getId());
                        if (fresh.getStatus() != AccountStatus.ACTIVE) return List.of();
                        return applyForMonth(fresh, due, time);
                    });
                    accountMonths++;
                    postedForAccount = true;
                    latestMonth = due;
                    for (LedgerTransaction entry : entries) {
                        if (entry.getType() == TransactionType.INTEREST) {
                            totalInterest = totalInterest.add(entry.getAmount());
                        } else if (entry.getType() == TransactionType.FEE) {
                            totalFees = totalFees.add(entry.getAmount());
                        }
                    }
                } catch (RuntimeException failure) {
                    // e.g. the monthly fee would breach the balance limit.
                    // Leave this account unmarked so the next login retries,
                    // but keep catching up the remaining accounts.
                    failedAccounts++;
                    break;
                }
                month = month.plusMonths(1);
            }
            if (postedForAccount) accountsAffected++;
        }

        CatchUpResult result = new CatchUpResult(accountMonths, accountsAffected,
                failedAccounts, totalInterest, totalFees, latestMonth);
        if (result.posted()) {
            transactions.executeWithoutResult(status -> notifications.notify(
                    "Monthly interest posted", result.summary(), "Monthly"));
        }
        return result;
    }

    List<LedgerTransaction> apply(Account account, LocalDateTime time) {
        return applyForMonth(account, YearMonth.from(time), time);
    }

    List<LedgerTransaction> applyForMonth(Account account, YearMonth month, LocalDateTime time) {
        account.preview(month);
        List<LedgerTransaction> entries = new ArrayList<>();
        BigDecimal before = account.getBalance();
        account.accrueInterest();
        BigDecimal interest = account.getBalance().subtract(before);
        if (interest.signum() > 0) {
            entries.add(ledger.save(new LedgerTransaction(account, TransactionType.INTEREST,
                    interest, "Monthly interest · " + month, time)));
        }
        BigDecimal fee = account.deductFees();
        if (fee.signum() > 0) {
            entries.add(ledger.save(new LedgerTransaction(account, TransactionType.FEE,
                    fee, "Maintenance fee · " + month, time)));
        }
        account.markProcessed(month);
        return List.copyOf(entries);
    }

    /** Outcome of one automatic catch-up run, for the login summary. */
    public record CatchUpResult(int accountMonths, int accountsAffected, int failedAccounts,
                                BigDecimal totalInterest, BigDecimal totalFees, YearMonth latestMonth) {
        public boolean posted() { return accountMonths > 0; }

        public String summary() {
            String month = latestMonth == null ? ""
                    : latestMonth.format(DateTimeFormatter.ofPattern("MMMM yyyy", Locale.ENGLISH));
            StringBuilder text = new StringBuilder("Monthly interest posted");
            if (!month.isEmpty()) text.append(" up to ").append(month);
            text.append(": ৳").append(totalInterest.toPlainString())
                    .append(" across ").append(accountsAffected)
                    .append(accountsAffected == 1 ? " account" : " accounts");
            if (totalFees.signum() > 0) {
                text.append(", fees ৳").append(totalFees.toPlainString());
            }
            text.append(".");
            if (failedAccounts > 0) {
                text.append(" ").append(failedAccounts)
                        .append(failedAccounts == 1 ? " account" : " accounts")
                        .append(" could not be processed and will be retried next time.");
            }
            return text.toString();
        }
    }
}
