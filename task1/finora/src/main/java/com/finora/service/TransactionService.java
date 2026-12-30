package com.finora.service;

import com.finora.domain.*;
import com.finora.exception.BankingException;
import com.finora.repository.LedgerRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDateTime;

@Service
public class TransactionService {
    private final AccountService accounts;
    private final LedgerRepository ledger;
    private final Clock clock;
    private final NotificationService notifications;

    public TransactionService(AccountService accounts, LedgerRepository ledger, Clock clock,
                              NotificationService notifications) {
        this.accounts = accounts;
        this.ledger = ledger;
        this.clock = clock;
        this.notifications = notifications;
    }

    @Transactional
    public LedgerTransaction submit(long accountId, long expectedVersion, TransactionType type,
                                    BigDecimal amount, String description) {
        Account account = accounts.get(accountId);
        if (account.getVersion() != expectedVersion) {
            throw new BankingException("Balance changed. Reload the account and confirm again.");
        }
        var entry = post(account, type, amount, description, LocalDateTime.now(clock));
        notifications.notify(type + " recorded", entry.getAmount() + " BDT · " + account.getAccountNumber()
                + " · balance " + entry.getBalanceAfter() + " BDT.", "Transaction");
        return entry;
    }

    // Historical demo postings use the same rules and run in the seeder's transaction.
    LedgerTransaction post(Account account, TransactionType type, BigDecimal value,
                           String description, LocalDateTime time) {
        BigDecimal amount = Money.positive(value);
        if (type == TransactionType.DEPOSIT) account.deposit(amount);
        else if (type == TransactionType.WITHDRAWAL) account.withdraw(amount);
        else throw new BankingException("Choose deposit or withdrawal.");
        return ledger.save(new LedgerTransaction(account, type, amount, description, time));
    }
}
