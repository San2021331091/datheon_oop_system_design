package com.finora.domain;

import com.finora.exception.BankingException;
import jakarta.persistence.*;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Objects;

/** A savings goal / DPS-style pot linked to an account (Monzo Pots, Citytouch DPS, bKash Savings). */
@Entity
@Table(name = "savings_goals")
public class SavingsGoal {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(nullable = false)
    private Long accountId;
    @Column(nullable = false, length = 100)
    private String name;
    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal targetAmount;
    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal savedAmount = Money.ZERO;
    private LocalDate targetDate;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private GoalStatus status = GoalStatus.ACTIVE;
    @Column(nullable = false)
    private LocalDateTime createdAt;
    @Version private long version;

    protected SavingsGoal() {}

    public SavingsGoal(Long accountId, String name, BigDecimal targetAmount, LocalDate targetDate, LocalDateTime createdAt) {
        this.accountId = Objects.requireNonNull(accountId);
        if (name == null || name.isBlank() || name.strip().length() > 100) {
            throw new BankingException("Enter a goal name of 1 to 100 characters.");
        }
        this.name = name.strip();
        this.targetAmount = Money.positive(targetAmount);
        this.targetDate = targetDate;
        this.createdAt = Objects.requireNonNull(createdAt);
    }

    public boolean contribute(BigDecimal value) {
        if (status == GoalStatus.CANCELLED) throw new BankingException("This goal is cancelled.");
        savedAmount = Money.balance(savedAmount.add(Money.positive(value)));
        boolean reached = savedAmount.compareTo(targetAmount) >= 0;
        if (reached) status = GoalStatus.COMPLETED;
        return reached;
    }

    public void withdraw(BigDecimal value) {
        if (status == GoalStatus.CANCELLED) throw new BankingException("This goal is cancelled.");
        BigDecimal amount = Money.positive(value);
        if (amount.compareTo(savedAmount) > 0) throw new BankingException("Goal holds only " + savedAmount + " BDT.");
        savedAmount = savedAmount.subtract(amount);
        if (status == GoalStatus.COMPLETED && savedAmount.compareTo(targetAmount) < 0) status = GoalStatus.ACTIVE;
    }

    public void cancel() {
        if (savedAmount.signum() != 0) throw new BankingException("Withdraw the saved money back to the account before cancelling the goal.");
        status = GoalStatus.CANCELLED;
    }

    public int progressPercent() {
        return savedAmount.multiply(BigDecimal.valueOf(100))
                .divide(targetAmount, 0, RoundingMode.HALF_EVEN).min(BigDecimal.valueOf(100)).intValue();
    }

    public Long getId() { return id; }
    public Long getAccountId() { return accountId; }
    public String getName() { return name; }
    public BigDecimal getTargetAmount() { return targetAmount; }
    public BigDecimal getSavedAmount() { return savedAmount; }
    public LocalDate getTargetDate() { return targetDate; }
    public GoalStatus getStatus() { return status; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public long getVersion() { return version; }
}
