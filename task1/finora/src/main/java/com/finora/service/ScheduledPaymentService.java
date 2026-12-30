package com.finora.service;

import com.finora.domain.*;
import com.finora.exception.BankingException;
import com.finora.repository.ScheduledPaymentRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Standing instructions (Astha / Citytouch scheduled transactions).
 * Due payments run only when the user presses "Process due payments" —
 * monthly interest and fees are never auto-processed, per the task instruction.
 */
@Service
@Transactional(readOnly = true)
public class ScheduledPaymentService {
    private final ScheduledPaymentRepository scheduled;
    private final PaymentService payments;
    private final AccountService accounts;
    private final NotificationService notifications;
    private final TransactionTemplate transactions;
    private final Clock clock;

    public ScheduledPaymentService(ScheduledPaymentRepository scheduled, PaymentService payments,
                                   AccountService accounts, NotificationService notifications,
                                   TransactionTemplate transactions, Clock clock) {
        this.scheduled = scheduled;
        this.payments = payments;
        this.accounts = accounts;
        this.notifications = notifications;
        this.transactions = transactions;
        this.clock = clock;
    }

    public List<ScheduledPayment> list() { return scheduled.findAllByOrderByNextDueDateAscIdAsc(); }

    @Transactional
    public ScheduledPayment create(long fromId, Long toId, Long beneficiaryId, BigDecimal amount,
                                   String description, String category, PaymentFrequency frequency,
                                   LocalDate firstDue, LocalDate endDate) {
        Account source = accounts.get(fromId);
        if (source.getStatus() != AccountStatus.ACTIVE) {
            throw new BankingException("Scheduled payments need an active source account.");
        }
        if (toId != null) {
            Account destination = accounts.get(toId);
            if (destination.getStatus() != AccountStatus.ACTIVE) {
                throw new BankingException("Scheduled transfers need an active destination account.");
            }
        }
        if (beneficiaryId != null) payments.getBeneficiary(beneficiaryId).ensurePayable();
        if (firstDue == null) throw new BankingException("Choose the first payment date.");
        if (firstDue.isBefore(LocalDate.now(clock))) throw new BankingException("First payment date cannot be in the past.");
        var saved = scheduled.save(new ScheduledPayment(fromId, toId, beneficiaryId, amount, description,
                category, frequency, firstDue, endDate, LocalDateTime.now(clock)));
        notifications.notify("Scheduled payment created",
                saved.getAmount() + " BDT " + frequency.toString().toLowerCase() + " from " + firstDue + ".", "Scheduled");
        return saved;
    }

    @Transactional
    public void cancel(long id) {
        var payment = get(id);
        payment.cancel();
        notifications.notify("Scheduled payment cancelled",
                payment.getAmount() + " BDT " + payment.getFrequency().toString().toLowerCase() + " payment cancelled.", "Scheduled");
    }

    public ScheduledPayment get(long id) {
        return scheduled.findById(id)
                .orElseThrow(() -> new BankingException("Scheduled payment not found. Refresh and try again."));
    }

    public record RunResult(int processed, int failed) {}

    /**
     * Each due payment runs in its own transaction. A failure rolls that payment
     * back completely, records the reason, and leaves it due for a later retry.
     */
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    public RunResult processDue() {
        LocalDate today = LocalDate.now(clock);
        List<Long> dueIds = transactions.execute(status -> scheduled
                .findByStatusAndNextDueDateLessThanEqualOrderByNextDueDateAscIdAsc(ScheduledStatus.ACTIVE, today)
                .stream().map(ScheduledPayment::getId).toList());
        int processed = 0;
        int failed = 0;
        for (Long id : dueIds == null ? List.<Long>of() : dueIds) {
            try {
                transactions.executeWithoutResult(status -> runOne(id, today));
                processed++;
            } catch (RuntimeException failure) {
                failed++;
                String message = failure instanceof BankingException
                        ? failure.getMessage() : "Payment could not be completed. Check the account and retry.";
                transactions.executeWithoutResult(status -> {
                    var payment = get(id);
                    payment.markFailed(message);
                    notifications.notify("Scheduled payment failed",
                            payment.getAmount() + " BDT due " + payment.getNextDueDate() + ": " + message, "Scheduled");
                });
            }
        }
        return new RunResult(processed, failed);
    }

    private void runOne(long id, LocalDate today) {
        var payment = get(id);
        if (!payment.isDue(today)) return;
        if (payment.getToAccountId() != null) {
            payments.transfer(payment.getFromAccountId(), payment.getToAccountId(),
                    payment.getAmount(), payment.getDescription());
        } else {
            payments.payBeneficiary(payment.getFromAccountId(), payment.getBeneficiaryId(),
                    payment.getAmount(), payment.getCategory(), payment.getDescription());
        }
        payment.markRun(LocalDateTime.now(clock));
        notifications.notify("Scheduled payment sent",
                payment.getAmount() + " BDT · next due " + payment.getNextDueDate() + ".", "Scheduled");
    }
}
