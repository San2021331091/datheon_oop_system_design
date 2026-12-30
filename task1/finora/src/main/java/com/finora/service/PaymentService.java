package com.finora.service;

import com.finora.domain.*;
import com.finora.exception.BankingException;
import com.finora.repository.BeneficiaryRepository;
import com.finora.repository.LedgerRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/**
 * Money movement between people: internal transfers, saved beneficiaries and
 * bill payments — the Send Money / Pay Bill core of bKash, Citytouch and Astha.
 */
@Service
@Transactional(readOnly = true)
public class PaymentService {
    private final AccountService accounts;
    private final BeneficiaryRepository beneficiaries;
    private final LedgerRepository ledger;
    private final NotificationService notifications;
    private final Clock clock;

    public PaymentService(AccountService accounts, BeneficiaryRepository beneficiaries, LedgerRepository ledger,
                          NotificationService notifications, Clock clock) {
        this.accounts = accounts;
        this.beneficiaries = beneficiaries;
        this.ledger = ledger;
        this.notifications = notifications;
        this.clock = clock;
    }

    public record TransferResult(LedgerTransaction debit, LedgerTransaction credit) {}

    @Transactional
    public TransferResult transfer(long fromId, long toId, BigDecimal value, String description) {
        if (fromId == toId) throw new BankingException("Choose a different destination account.");
        BigDecimal amount = Money.positive(value);
        Account from = accounts.get(fromId);
        Account to = accounts.get(toId);
        String reference = "TRF-" + UUID.randomUUID().toString().replace("-", "").substring(0, 16).toUpperCase();
        String note = description == null || description.isBlank() ? "Transfer" : description.strip();
        // Domain methods enforce status and the withdrawal floor on both sides.
        // Both postings share one reference and one database transaction: atomic.
        from.withdraw(amount);
        to.deposit(amount);
        LocalDateTime time = LocalDateTime.now(clock);
        var debit = ledger.save(new LedgerTransaction(from, TransactionType.TRANSFER_OUT, amount,
                note + " · to " + to.getAccountNumber(), time, reference, "Transfer", null));
        var credit = ledger.save(new LedgerTransaction(to, TransactionType.TRANSFER_IN, amount,
                note + " · from " + from.getAccountNumber(), time, reference, "Transfer", null));
        notifications.notify("Transfer sent", amount + " BDT from " + from.getAccountNumber()
                + " to " + to.getAccountNumber() + ".", "Transfer");
        return new TransferResult(debit, credit);
    }

    @Transactional
    public LedgerTransaction payBeneficiary(long fromId, long beneficiaryId, BigDecimal value,
                                            String category, String description) {
        BigDecimal amount = Money.positive(value);
        Beneficiary beneficiary = getBeneficiary(beneficiaryId);
        beneficiary.ensurePayable();
        Account from = accounts.get(fromId);
        from.withdraw(amount);
        boolean bill = beneficiary.getType() == BeneficiaryType.BILLER;
        String effectiveCategory = category == null || category.isBlank()
                ? (bill ? "Bill payment" : "Transfer") : category.strip();
        String note = description == null || description.isBlank()
                ? (bill ? "Bill payment" : "Payment") + " · " + beneficiary.getName()
                : description.strip();
        String reference = (bill ? "BILL-" : "PAY-")
                + UUID.randomUUID().toString().replace("-", "").substring(0, 16).toUpperCase();
        var entry = ledger.save(new LedgerTransaction(from,
                bill ? TransactionType.BILL_PAYMENT : TransactionType.TRANSFER_OUT, amount,
                note + " · " + beneficiary.getProvider() + " " + beneficiary.maskedReference(),
                LocalDateTime.now(clock), reference, effectiveCategory, null));
        notifications.notify(bill ? "Bill paid" : "Payment sent",
                amount + " BDT to " + beneficiary.getName() + " (" + beneficiary.getProvider() + ").",
                effectiveCategory);
        return entry;
    }

    public List<Beneficiary> beneficiaries() { return beneficiaries.findAllByOrderByName(); }

    public Beneficiary getBeneficiary(long id) {
        return beneficiaries.findById(id)
                .orElseThrow(() -> new BankingException("Beneficiary not found. Refresh and try again."));
    }

    @Transactional
    public Beneficiary addBeneficiary(String name, BeneficiaryType type, String provider, String reference) {
        if (type == null) throw new BankingException("Choose a beneficiary type.");
        var saved = beneficiaries.save(new Beneficiary(name, type, provider, reference, LocalDateTime.now(clock)));
        notifications.notify("Beneficiary added", saved.getName() + " · " + saved.getProvider()
                + " " + saved.maskedReference(), "Beneficiary");
        return saved;
    }

    @Transactional
    public void deactivateBeneficiary(long id) {
        var beneficiary = getBeneficiary(id);
        beneficiary.deactivate();
        notifications.notify("Beneficiary removed", beneficiary.getName() + " can no longer be paid.", "Beneficiary");
    }
}
