package com.finora.service;

import com.finora.domain.*;
import com.finora.exception.BankingException;
import com.finora.repository.LedgerRepository;
import com.finora.repository.SavingsGoalRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/** Savings goals / DPS-style pots (bKash Savings, Citytouch DPS, Monzo Pots, Revolut Vaults). */
@Service
@Transactional(readOnly = true)
public class GoalService {
    private final SavingsGoalRepository goals;
    private final AccountService accounts;
    private final LedgerRepository ledger;
    private final NotificationService notifications;
    private final Clock clock;

    public GoalService(SavingsGoalRepository goals, AccountService accounts, LedgerRepository ledger,
                       NotificationService notifications, Clock clock) {
        this.goals = goals;
        this.accounts = accounts;
        this.ledger = ledger;
        this.notifications = notifications;
        this.clock = clock;
    }

    public List<SavingsGoal> list() { return goals.findAllByOrderById(); }

    public SavingsGoal get(long id) {
        return goals.findById(id).orElseThrow(() -> new BankingException("Goal not found. Refresh and try again."));
    }

    @Transactional
    public SavingsGoal create(long accountId, String name, BigDecimal target, LocalDate targetDate) {
        Account account = accounts.get(accountId);
        if (account.getStatus() != AccountStatus.ACTIVE) {
            throw new BankingException("Goals can only be linked to an active account.");
        }
        var saved = goals.save(new SavingsGoal(accountId, name, target, targetDate, LocalDateTime.now(clock)));
        notifications.notify("Savings goal created", saved.getName() + " · target " + saved.getTargetAmount() + " BDT.", "Goal");
        return saved;
    }

    @Transactional
    public LedgerTransaction contribute(long goalId, BigDecimal value) {
        BigDecimal amount = Money.positive(value);
        SavingsGoal goal = get(goalId);
        Account account = accounts.get(goal.getAccountId());
        account.withdraw(amount);
        boolean reached = goal.contribute(amount);
        var entry = ledger.save(new LedgerTransaction(account, TransactionType.GOAL_DEPOSIT, amount,
                "Goal deposit · " + goal.getName(), LocalDateTime.now(clock), reference(), "Savings goal", null));
        notifications.notify(reached ? "Goal reached" : "Goal deposit",
                amount + " BDT added to " + goal.getName() + " (" + goal.getSavedAmount()
                        + " of " + goal.getTargetAmount() + " BDT).", "Goal");
        return entry;
    }

    @Transactional
    public LedgerTransaction withdraw(long goalId, BigDecimal value) {
        BigDecimal amount = Money.positive(value);
        SavingsGoal goal = get(goalId);
        Account account = accounts.get(goal.getAccountId());
        goal.withdraw(amount);
        account.deposit(amount);
        var entry = ledger.save(new LedgerTransaction(account, TransactionType.GOAL_WITHDRAWAL, amount,
                "Goal withdrawal · " + goal.getName(), LocalDateTime.now(clock), reference(), "Savings goal", null));
        notifications.notify("Goal withdrawal", amount + " BDT returned from " + goal.getName()
                + " to " + account.getAccountNumber() + ".", "Goal");
        return entry;
    }

    @Transactional
    public void cancel(long goalId) {
        var goal = get(goalId);
        goal.cancel();
        notifications.notify("Goal cancelled", goal.getName() + " was cancelled.", "Goal");
    }

    private String reference() {
        return "GOAL-" + UUID.randomUUID().toString().replace("-", "").substring(0, 16).toUpperCase();
    }
}
