package com.finora.domain;

import com.finora.exception.BankingException;
import jakarta.persistence.*;
import org.hibernate.annotations.Immutable;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Objects;

@Entity @Immutable
@Table(name = "ledger_transactions")
public class LedgerTransaction {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private Long accountId;
    @Enumerated(EnumType.STRING)
    private TransactionType type;
    @Column(precision = 19, scale = 2)
    private BigDecimal amount;
    @Column(precision = 19, scale = 2)
    private BigDecimal balanceAfter;
    @Column(length = 200)
    private String description;
    private LocalDateTime postedAt;
    @Column(length = 64)
    private String referenceId;
    @Column(length = 40)
    private String category;
    private Long reversalOfId;

    protected LedgerTransaction() {}

    public LedgerTransaction(Account account, TransactionType type, BigDecimal amount,
                             String description, LocalDateTime postedAt) {
        this(account, type, amount, description, postedAt, null, null, null);
    }

    public LedgerTransaction(Account account, TransactionType type, BigDecimal amount,
                             String description, LocalDateTime postedAt,
                             String referenceId, String category, Long reversalOfId) {
        this.accountId = Objects.requireNonNull(account.getId());
        this.type = Objects.requireNonNull(type);
        this.amount = Money.positive(amount);
        this.balanceAfter = account.getBalance();
        this.description = description == null || description.isBlank() ? type.toString() : description.strip();
        if (this.description.length() > 200) throw new BankingException("Description exceeds 200 characters.");
        this.postedAt = Objects.requireNonNull(postedAt);
        this.referenceId = referenceId;
        this.category = category == null || category.isBlank() ? null : category.strip();
        this.reversalOfId = reversalOfId;
    }

    public Long getId() { return id; }
    public Long getAccountId() { return accountId; }
    public TransactionType getType() { return type; }
    public BigDecimal getAmount() { return amount; }
    public BigDecimal getBalanceAfter() { return balanceAfter; }
    public String getDescription() { return description; }
    public LocalDateTime getPostedAt() { return postedAt; }
    public String getReferenceId() { return referenceId; }
    public String getCategory() { return category; }
    public Long getReversalOfId() { return reversalOfId; }
}
