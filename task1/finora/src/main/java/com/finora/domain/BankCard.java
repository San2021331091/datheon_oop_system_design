package com.finora.domain;

import com.finora.exception.BankingException;
import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Objects;

/**
 * A demo debit card linked to an account. Only the last four digits exist;
 * no full card number or PIN is ever stored (see the task instruction, section 13).
 */
@Entity
@Table(name = "bank_cards")
public class BankCard {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(nullable = false)
    private Long accountId;
    @Column(nullable = false, length = 100)
    private String holderName;
    @Column(nullable = false, length = 4)
    private String lastFour;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private CardStatus status = CardStatus.INACTIVE;
    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal dailyLimit;
    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal spentToday = Money.ZERO;
    private LocalDate spentOn;
    @Column(nullable = false)
    private LocalDate expiryDate;
    @Column(nullable = false)
    private LocalDateTime createdAt;
    @Version private long version;

    protected BankCard() {}

    public BankCard(Long accountId, String holderName, String lastFour, BigDecimal dailyLimit,
                    LocalDate expiryDate, LocalDateTime createdAt) {
        this.accountId = Objects.requireNonNull(accountId);
        if (holderName == null || holderName.isBlank()) throw new BankingException("Card holder name is required.");
        this.holderName = holderName.strip();
        if (lastFour == null || !lastFour.matches("[0-9]{4}")) throw new BankingException("Invalid demo card reference.");
        this.lastFour = lastFour;
        this.dailyLimit = Money.positive(dailyLimit);
        this.expiryDate = Objects.requireNonNull(expiryDate);
        this.createdAt = Objects.requireNonNull(createdAt);
    }

    public String maskedNumber() { return "•••• •••• •••• " + lastFour; }

    /** A newly issued card must be activated before any use, like real banking. */
    public void activate() {
        if (status != CardStatus.INACTIVE) throw new BankingException("Only an inactive card can be activated.");
        status = CardStatus.ACTIVE;
    }

    public void freeze() {
        if (status != CardStatus.ACTIVE) throw new BankingException("Only an active card can be frozen.");
        status = CardStatus.FROZEN;
    }

    public void unfreeze() {
        if (status != CardStatus.FROZEN) throw new BankingException("Only a frozen card can be unfrozen.");
        status = CardStatus.ACTIVE;
    }

    public void block() {
        if (status == CardStatus.BLOCKED) throw new BankingException("Card is already blocked.");
        status = CardStatus.BLOCKED;
    }

    /** Admin unblock: a blocked card returns to Active (this is a simulation;
        the admin can reverse a block instead of issuing a new card). */
    public void unblock() {
        if (status != CardStatus.BLOCKED) throw new BankingException("Only a blocked card can be unblocked.");
        status = CardStatus.ACTIVE;
    }

    public void setDailyLimit(BigDecimal limit) {
        if (status == CardStatus.INACTIVE) throw new BankingException("Activate the card first, then change its limit.");
        if (status == CardStatus.BLOCKED) throw new BankingException("A blocked card cannot be changed. Unblock it first.");
        dailyLimit = Money.positive(limit);
    }

    /** Authorise a purchase against status, expiry and the daily limit; records today's spend. */
    public void authorize(BigDecimal value, LocalDate today) {
        if (status == CardStatus.INACTIVE) throw new BankingException("Activate the card first. New cards cannot be used until activated.");
        if (status == CardStatus.FROZEN) throw new BankingException("Card is frozen. Unfreeze it in Cards & Loans to pay.");
        if (status == CardStatus.BLOCKED) throw new BankingException("Card is blocked and cannot be used.");
        if (expiryDate.isBefore(today)) throw new BankingException("Card has expired. Issue a new card.");
        BigDecimal amount = Money.positive(value);
        BigDecimal alreadySpent = today.equals(spentOn) ? spentToday : Money.ZERO;
        if (alreadySpent.add(amount).compareTo(dailyLimit) > 0) {
            throw new BankingException("Purchase exceeds the card daily limit of " + dailyLimit + " BDT.");
        }
        spentOn = today;
        spentToday = alreadySpent.add(amount);
    }

    public BigDecimal spentOn(LocalDate today) {
        return today.equals(spentOn) ? spentToday : Money.ZERO;
    }

    public Long getId() { return id; }
    public Long getAccountId() { return accountId; }
    public String getHolderName() { return holderName; }
    public String getLastFour() { return lastFour; }
    public CardStatus getStatus() { return status; }
    public BigDecimal getDailyLimit() { return dailyLimit; }
    public LocalDate getExpiryDate() { return expiryDate; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public long getVersion() { return version; }
}
