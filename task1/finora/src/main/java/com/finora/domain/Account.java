package com.finora.domain;

import com.finora.exception.BankingException;
import jakarta.persistence.*;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.Objects;

@Entity
@Table(name = "accounts")
@Inheritance(strategy = InheritanceType.SINGLE_TABLE)
@DiscriminatorColumn(name = "account_type")
public abstract class Account {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(nullable = false, unique = true, length = 32)
    private String accountNumber;
    @Column(nullable = false, length = 100)
    private String accountHolderName;
    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal balance = Money.ZERO;
    @Enumerated(EnumType.STRING)
    private AccountStatus status = AccountStatus.ACTIVE;
    private LocalDateTime createdAt;
    private LocalDate lastProcessedMonth;
    @Version private long version;

    protected Account() {}

    protected Account(String number, String holder, LocalDateTime createdAt) {
        if (number == null || number.isBlank() || number.length() > 32) {
            throw new BankingException("Invalid account number.");
        }
        if (holder == null || holder.isBlank() || holder.strip().length() > 100) {
            throw new BankingException("Enter a fictional holder name of 1 to 100 characters.");
        }
        this.accountNumber = number.strip();
        this.accountHolderName = holder.strip();
        this.createdAt = Objects.requireNonNull(createdAt);
    }

    public abstract AccountType type();
    protected abstract BigDecimal withdrawalFloor();
    public abstract BigDecimal monthlyInterest();
    public abstract BigDecimal monthlyFee();
    public abstract void accrueInterest();
    public abstract BigDecimal deductFees();

    protected final BigDecimal interestAt(BigDecimal annualRate) {
        return balance.multiply(annualRate).divide(BigDecimal.valueOf(12), 2, RoundingMode.HALF_EVEN);
    }

    protected final void ensureActive() {
        if (status != AccountStatus.ACTIVE) throw new BankingException("Account is frozen or closed.");
    }

    public void deposit(BigDecimal amount) {
        ensureActive();
        balance = Money.balance(balance.add(Money.positive(amount)));
    }

    public void withdraw(BigDecimal amount) {
        ensureActive();
        BigDecimal remaining = balance.subtract(Money.positive(amount));
        if (remaining.compareTo(withdrawalFloor()) < 0) {
            throw new BankingException("Withdrawal or fee would breach the balance limit of " + withdrawalFloor() + " BDT.");
        }
        balance = remaining;
    }

    public void freeze() {
        ensureActive();
        status = AccountStatus.FROZEN;
    }

    public void unfreeze() {
        if (status != AccountStatus.FROZEN) throw new BankingException("Only a frozen account can be unfrozen.");
        status = AccountStatus.ACTIVE;
    }

    public void close() {
        if (status == AccountStatus.CLOSED) throw new BankingException("Account is already closed.");
        if (balance.signum() != 0) throw new BankingException("Only a zero-balance account can be closed. Move or withdraw the remaining balance first.");
        status = AccountStatus.CLOSED;
    }

    public MonthlyQuote preview(YearMonth month) {
        ensureActive();
        if (lastProcessedMonth != null && !month.atDay(1).isAfter(lastProcessedMonth)) {
            throw new BankingException("Monthly processing is already complete for " + month + ".");
        }
        BigDecimal interest = monthlyInterest();
        BigDecimal fee = monthlyFee();
        BigDecimal result = Money.balance(balance.add(interest)).subtract(fee);
        if (fee.signum() > 0 && result.compareTo(withdrawalFloor()) < 0) {
            throw new BankingException("Insufficient funds for the monthly fee.");
        }
        return new MonthlyQuote(id, version, month, interest, fee, result);
    }

    public void markProcessed(YearMonth month) {
        ensureActive();
        lastProcessedMonth = month.atDay(1);
    }

    public record MonthlyQuote(Long accountId, long version, YearMonth month, BigDecimal interest,
                               BigDecimal fee, BigDecimal resultingBalance) {}

    public Long getId() { return id; }
    public String getAccountNumber() { return accountNumber; }
    public String getAccountHolderName() { return accountHolderName; }
    public BigDecimal getBalance() { return balance; }
    public AccountStatus getStatus() { return status; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    /** Last month whose interest/fees were posted, or null if none yet. */
    public YearMonth getLastProcessedMonth() {
        return lastProcessedMonth == null ? null : YearMonth.from(lastProcessedMonth);
    }
    public long getVersion() { return version; }
}
