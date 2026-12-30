package com.finora.service;

import com.finora.domain.*;
import com.finora.exception.BankingException;
import com.finora.repository.BankCardRepository;
import com.finora.repository.LedgerRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

/** Demo debit cards with freeze / block / daily-limit controls (Citytouch, Revolut, Monzo, Chase). */
@Service
@Transactional(readOnly = true)
public class CardService {
    private static final int MAX_CARDS_PER_ACCOUNT = 3;
    /** A card daily limit may never exceed this share of the linked balance. */
    public static final BigDecimal DAILY_LIMIT_BALANCE_SHARE = new BigDecimal("0.25");
    private final BankCardRepository cards;
    private final AccountService accounts;
    private final LedgerRepository ledger;
    private final NotificationService notifications;
    private final Clock clock;
    private final SecureRandom random = new SecureRandom();

    public CardService(BankCardRepository cards, AccountService accounts, LedgerRepository ledger,
                       NotificationService notifications, Clock clock) {
        this.cards = cards;
        this.accounts = accounts;
        this.ledger = ledger;
        this.notifications = notifications;
        this.clock = clock;
    }

    public List<BankCard> list() { return cards.findAllByOrderById(); }

    public BankCard get(long id) {
        return cards.findById(id).orElseThrow(() -> new BankingException("Card not found. Refresh and try again."));
    }

    /** Highest daily limit allowed for a balance: 25%, floored to the paisa. */
    public static BigDecimal maximumDailyLimit(BigDecimal balance) {
        if (balance == null || balance.signum() <= 0) return Money.ZERO;
        return balance.multiply(DAILY_LIMIT_BALANCE_SHARE).setScale(2, RoundingMode.FLOOR);
    }

    private BigDecimal validateDailyLimit(Account account, BigDecimal dailyLimit) {
        BigDecimal amount = Money.positive(dailyLimit);
        BigDecimal maximum = maximumDailyLimit(account.getBalance());
        if (maximum.signum() <= 0) {
            throw new BankingException("The account balance is too low for a card daily limit. "
                    + "Deposit money first, then try again.");
        }
        if (amount.compareTo(maximum) > 0) {
            throw new BankingException("Daily limit cannot exceed 25% of the account balance "
                    + "(maximum \u09f3" + String.format(Locale.US, "%,.2f", maximum)
                    + " for this account).");
        }
        return amount;
    }

    @Transactional
    public BankCard issue(long accountId, BigDecimal dailyLimit) {
        Account account = accounts.get(accountId);
        if (account.getStatus() != AccountStatus.ACTIVE) {
            throw new BankingException("Cards can only be issued for an active account.");
        }
        BigDecimal limit = validateDailyLimit(account, dailyLimit);
        if (cards.countByAccountIdAndStatusNot(accountId, CardStatus.BLOCKED) >= MAX_CARDS_PER_ACCOUNT) {
            throw new BankingException("This account already has " + MAX_CARDS_PER_ACCOUNT + " cards. Block one before issuing another.");
        }
        String lastFour = String.format("%04d", random.nextInt(10000));
        LocalDate expiry = YearMonth.now(clock).plusYears(3).atEndOfMonth();
        var saved = cards.save(new BankCard(accountId, account.getAccountHolderName(), lastFour,
                limit, expiry, LocalDateTime.now(clock)));
        notifications.notify("Card issued", "Demo card " + saved.maskedNumber()
                + " linked to " + account.getAccountNumber() + ". Activate it before use.", "Card");
        return saved;
    }

    @Transactional
    public void activate(long id) {
        var card = get(id);
        card.activate();
        notifications.notify("Card activated", "Card " + card.maskedNumber() + " is ready to use.", "Card");
    }

    @Transactional
    public void freeze(long id) {
        var card = get(id);
        card.freeze();
        notifications.notify("Card frozen", "Card " + card.maskedNumber() + " cannot be used until unfrozen.", "Card");
    }

    @Transactional
    public void unfreeze(long id) {
        var card = get(id);
        card.unfreeze();
        notifications.notify("Card unfrozen", "Card " + card.maskedNumber() + " can be used again.", "Card");
    }

    @Transactional
    public void block(long id) {
        var card = get(id);
        card.block();
        notifications.notify("Card blocked", "Card " + card.maskedNumber() + " is blocked. An admin can unblock it.", "Card");
    }

    @Transactional
    public void unblock(long id) {
        var card = get(id);
        card.unblock();
        notifications.notify("Card unblocked", "Card " + card.maskedNumber() + " was unblocked by the admin and is active again.", "Card");
    }

    @Transactional
    public void setDailyLimit(long id, BigDecimal limit) {
        var card = get(id);
        Account account = accounts.get(card.getAccountId());
        card.setDailyLimit(validateDailyLimit(account, limit));
        notifications.notify("Card limit updated", "Card " + card.maskedNumber()
                + " daily limit is now " + card.getDailyLimit() + " BDT.", "Card");
    }

    /** Simulate a merchant purchase: card controls first, then the account policy, then the ledger. */
    @Transactional
    public LedgerTransaction purchase(long cardId, BigDecimal value, String merchant) {
        BigDecimal amount = Money.positive(value);
        BankCard card = get(cardId);
        card.authorize(amount, LocalDate.now(clock));
        Account account = accounts.get(card.getAccountId());
        account.withdraw(amount);
        String name = merchant == null || merchant.isBlank() ? "Demo merchant" : merchant.strip();
        if (name.length() > 120) throw new BankingException("Merchant name exceeds 120 characters.");
        var entry = ledger.save(new LedgerTransaction(account, TransactionType.CARD_PAYMENT, amount,
                "Card payment · " + name + " · " + card.maskedNumber(), LocalDateTime.now(clock),
                "CARD-" + UUID.randomUUID().toString().replace("-", "").substring(0, 16).toUpperCase(),
                "Card payment", null));
        notifications.notify("Card payment", amount + " BDT at " + name + " with card " + card.maskedNumber() + ".", "Card");
        return entry;
    }
}
