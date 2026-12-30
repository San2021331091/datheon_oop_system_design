package com.finora.domain;

import com.finora.exception.BankingException;
import jakarta.persistence.*;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.Objects;

/**
 * A demo personal loan. Interest is simple and shown up front:
 * total payable = principal + principal x annual rate x term / 12.
 */
@Entity
@Table(name = "loans")
public class Loan {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(nullable = false)
    private Long accountId;
    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal principal;
    @Column(nullable = false, precision = 9, scale = 8)
    private BigDecimal annualRate;
    @Column(nullable = false)
    private int termMonths;
    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal totalPayable;
    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal monthlyPayment;
    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal outstanding;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private LoanStatus status = LoanStatus.ACTIVE;
    @Column(nullable = false)
    private LocalDateTime disbursedAt;
    @Column(nullable = false)
    private LocalDate nextDueDate;
    @Column(nullable = false)
    private int paymentsMade;
    @Version private long version;

    protected Loan() {}

    public Loan(Long accountId, BigDecimal principal, BigDecimal annualRate, int termMonths, LocalDateTime disbursedAt) {
        this.accountId = Objects.requireNonNull(accountId);
        this.principal = Money.positive(principal);
        this.annualRate = Money.annualRate(annualRate);
        if (termMonths < 3 || termMonths > 36) throw new BankingException("Loan term must be between 3 and 36 months.");
        this.termMonths = termMonths;
        BigDecimal interest = this.principal.multiply(this.annualRate)
                .multiply(BigDecimal.valueOf(termMonths))
                .divide(BigDecimal.valueOf(12), 2, RoundingMode.HALF_EVEN);
        this.totalPayable = this.principal.add(interest);
        this.monthlyPayment = totalPayable.divide(BigDecimal.valueOf(termMonths), 2, RoundingMode.HALF_EVEN);
        this.outstanding = totalPayable;
        this.disbursedAt = Objects.requireNonNull(disbursedAt);
        this.nextDueDate = disbursedAt.toLocalDate().plusMonths(1);
    }

    public BigDecimal totalInterest() { return totalPayable.subtract(principal); }

    public void repay(BigDecimal value) {
        if (status != LoanStatus.ACTIVE) throw new BankingException("This loan is already paid off.");
        BigDecimal amount = Money.positive(value);
        if (amount.compareTo(outstanding) > 0) {
            throw new BankingException("Repayment exceeds the outstanding amount of " + outstanding + " BDT.");
        }
        outstanding = outstanding.subtract(amount);
        paymentsMade++;
        YearMonth nextMonth = YearMonth.from(nextDueDate).plusMonths(1);
        int dueDay = disbursedAt.toLocalDate().getDayOfMonth();
        nextDueDate = nextMonth.atDay(Math.min(dueDay, nextMonth.lengthOfMonth()));
        if (outstanding.signum() == 0) status = LoanStatus.PAID_OFF;
    }

    public Long getId() { return id; }
    public Long getAccountId() { return accountId; }
    public BigDecimal getPrincipal() { return principal; }
    public BigDecimal getAnnualRate() { return annualRate; }
    public int getTermMonths() { return termMonths; }
    public BigDecimal getTotalPayable() { return totalPayable; }
    public BigDecimal getMonthlyPayment() { return monthlyPayment; }
    public BigDecimal getOutstanding() { return outstanding; }
    public LoanStatus getStatus() { return status; }
    public LocalDateTime getDisbursedAt() { return disbursedAt; }
    public LocalDate getNextDueDate() { return nextDueDate; }
    public int getPaymentsMade() { return paymentsMade; }
    public long getVersion() { return version; }
}
