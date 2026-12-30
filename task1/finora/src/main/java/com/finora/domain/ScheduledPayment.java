package com.finora.domain;

import com.finora.exception.BankingException;
import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Objects;

/** A standing instruction: a recurring transfer or bill payment the user can cancel any time. */
@Entity
@Table(name = "scheduled_payments")
public class ScheduledPayment {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(nullable = false)
    private Long fromAccountId;
    private Long toAccountId;
    private Long beneficiaryId;
    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal amount;
    @Column(nullable = false, length = 200)
    private String description;
    @Column(length = 40)
    private String category;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private PaymentFrequency frequency;
    @Column(nullable = false)
    private LocalDate nextDueDate;
    @Column(name = "monthly_day", nullable = false)
    private int monthlyDay;
    private LocalDate endDate;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private ScheduledStatus status = ScheduledStatus.ACTIVE;
    private LocalDateTime lastRunAt;
    @Column(length = 300)
    private String lastError;
    @Column(nullable = false)
    private LocalDateTime createdAt;
    @Version private long version;

    protected ScheduledPayment() {}

    public ScheduledPayment(Long fromAccountId, Long toAccountId, Long beneficiaryId, BigDecimal amount,
                            String description, String category, PaymentFrequency frequency,
                            LocalDate nextDueDate, LocalDate endDate, LocalDateTime createdAt) {
        this.fromAccountId = Objects.requireNonNull(fromAccountId);
        if ((toAccountId == null) == (beneficiaryId == null)) {
            throw new BankingException("Choose exactly one destination: a Finora account or a saved beneficiary.");
        }
        if (fromAccountId.equals(toAccountId)) throw new BankingException("Choose a different destination account.");
        this.toAccountId = toAccountId;
        this.beneficiaryId = beneficiaryId;
        this.amount = Money.positive(amount);
        this.description = description == null || description.isBlank() ? "Scheduled payment" : description.strip();
        if (this.description.length() > 200) throw new BankingException("Description exceeds 200 characters.");
        this.category = category == null || category.isBlank() ? null : category.strip();
        this.frequency = Objects.requireNonNull(frequency, "Choose how often this payment repeats.");
        this.nextDueDate = Objects.requireNonNull(nextDueDate, "Choose the first payment date.");
        this.monthlyDay = nextDueDate.getDayOfMonth();
        if (endDate != null && endDate.isBefore(nextDueDate)) {
            throw new BankingException("End date must not be before the first payment date.");
        }
        this.endDate = endDate;
        this.createdAt = Objects.requireNonNull(createdAt);
    }

    public boolean isDue(LocalDate today) {
        return status == ScheduledStatus.ACTIVE && !nextDueDate.isAfter(today);
    }

    public void cancel() {
        if (status != ScheduledStatus.ACTIVE) throw new BankingException("Only an active scheduled payment can be cancelled.");
        status = ScheduledStatus.CANCELLED;
    }

    /** Advance after a successful run; completes when the next date passes the end date. */
    public void markRun(LocalDateTime time) {
        lastRunAt = time;
        lastError = null;
        LocalDate next = frequency.next(nextDueDate, monthlyDay);
        if (endDate != null && next.isAfter(endDate)) {
            status = ScheduledStatus.COMPLETED;
            nextDueDate = endDate;
        } else {
            nextDueDate = next;
        }
    }

    /** A failed run stays due so it can be retried after the problem is fixed. */
    public void markFailed(String message) {
        lastError = message == null ? "Payment failed." : message.substring(0, Math.min(300, message.length()));
    }

    public Long getId() { return id; }
    public Long getFromAccountId() { return fromAccountId; }
    public Long getToAccountId() { return toAccountId; }
    public Long getBeneficiaryId() { return beneficiaryId; }
    public BigDecimal getAmount() { return amount; }
    public String getDescription() { return description; }
    public String getCategory() { return category; }
    public PaymentFrequency getFrequency() { return frequency; }
    public LocalDate getNextDueDate() { return nextDueDate; }
    public LocalDate getEndDate() { return endDate; }
    public ScheduledStatus getStatus() { return status; }
    public LocalDateTime getLastRunAt() { return lastRunAt; }
    public String getLastError() { return lastError; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public long getVersion() { return version; }
}
