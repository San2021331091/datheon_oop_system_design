package com.finora.service;

import com.finora.config.Policies;
import com.finora.domain.*;
import com.finora.exception.BankingException;
import com.finora.repository.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Service
@Transactional(readOnly = true)
public class AccountService {
    private final AccountRepository accounts;
    private final Policies policies;
    private final Clock clock;
    private final NotificationService notifications;
    private final ScheduledPaymentRepository scheduled;
    private final LoanRepository loans;
    private final SavingsGoalRepository goals;
    private final BankCardRepository cards;

    public AccountService(AccountRepository accounts, Policies policies, Clock clock,
                          NotificationService notifications, ScheduledPaymentRepository scheduled,
                          LoanRepository loans, SavingsGoalRepository goals, BankCardRepository cards) {
        this.accounts = accounts;
        this.policies = policies;
        this.clock = clock;
        this.notifications = notifications;
        this.scheduled = scheduled;
        this.loans = loans;
        this.goals = goals;
        this.cards = cards;
    }

    public List<Account> list() { return accounts.findAllByOrderById(); }

    public Account get(long id) {
        return accounts.findById(id).orElseThrow(() -> new BankingException("Account not found. Refresh and try again."));
    }

    @Transactional
    public Account create(AccountType type, String holder) {
        if (type == null) throw new BankingException("Choose an account type.");
        String number = "FN-" + UUID.randomUUID().toString().replace("-", "").substring(0, 12).toUpperCase();
        var saved = accounts.save(policies.open(type, number, holder, LocalDateTime.now(clock)));
        notifications.notify("Account opened", type + " account " + number + " for " + saved.getAccountHolderName() + ".", "Account");
        return saved;
    }

    @Transactional
    public Account freeze(long id) {
        Account account = get(id);
        account.freeze();
        notifications.notify("Account frozen", account.getAccountNumber()
                + " is frozen. Deposits, withdrawals and payments are blocked until unfrozen.", "Account");
        return account;
    }

    @Transactional
    public Account unfreeze(long id) {
        Account account = get(id);
        account.unfreeze();
        notifications.notify("Account unfrozen", account.getAccountNumber() + " is active again.", "Account");
        return account;
    }

    /**
     * Close only at zero balance, with no active loan, no money parked in a goal
     * and no active scheduled payment. Linked cards are blocked automatically.
     */
    @Transactional
    public Account close(long id) {
        Account account = get(id);
        if (loans.existsByAccountIdAndStatus(id, LoanStatus.ACTIVE)) {
            throw new BankingException("Repay the active loan before closing this account.");
        }
        if (scheduled.existsByFromAccountIdAndStatus(id, ScheduledStatus.ACTIVE)) {
            throw new BankingException("Cancel active scheduled payments from this account before closing it.");
        }
        boolean goalMoney = goals.findAllByOrderById().stream()
                .anyMatch(g -> g.getAccountId() == id && g.getSavedAmount().signum() > 0
                        && g.getStatus() != GoalStatus.CANCELLED);
        if (goalMoney) {
            throw new BankingException("Withdraw goal savings back to the account before closing it.");
        }
        account.close();
        cards.findByAccountIdOrderById(id).stream()
                .filter(c -> c.getStatus() != CardStatus.BLOCKED)
                .forEach(BankCard::block);
        notifications.notify("Account closed", account.getAccountNumber() + " is closed. Its ledger history is kept.", "Account");
        return account;
    }
}
