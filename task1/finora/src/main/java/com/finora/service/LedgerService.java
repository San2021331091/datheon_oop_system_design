package com.finora.service;

import com.finora.domain.*;
import com.finora.exception.BankingException;
import com.finora.repository.LedgerRepository;
import org.springframework.data.domain.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import java.time.*;
import java.util.*;

@Service
public class LedgerService {
    private final LedgerRepository ledger;
    private final AccountService accounts;
    private final NotificationService notifications;
    private final Clock clock;

    public LedgerService(LedgerRepository ledger, AccountService accounts,
                         NotificationService notifications, Clock clock) {
        this.ledger = ledger;
        this.accounts = accounts;
        this.notifications = notifications;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public Page<LedgerTransaction> history(Long account, TransactionType type, LocalDate from, LocalDate to,
                                           int page, int size) {
        if (from != null && to != null && from.isAfter(to)) throw new BankingException("Start date must precede the end date.");
        LocalDate start = from == null ? LocalDate.of(1, 1, 1) : from;
        LocalDate end = to == null ? LocalDate.of(9999, 12, 31) : to;
        return ledger.history(account, type, start.atStartOfDay(), end.plusDays(1).atStartOfDay(),
                PageRequest.of(page, size));
    }

    /**
     * Reverse a posting with a compensating ledger entry. History is never
     * edited or deleted. A transfer reverses both legs atomically.
     */
    @Transactional
    public List<LedgerTransaction> reverse(long entryId, String reason) {
        LedgerTransaction original = ledger.findById(entryId)
                .orElseThrow(() -> new BankingException("Ledger entry not found. Refresh and try again."));
        List<LedgerTransaction> legs = switch (original.getType()) {
            case DEPOSIT, WITHDRAWAL, BILL_PAYMENT, CARD_PAYMENT -> List.of(original);
            case TRANSFER_IN, TRANSFER_OUT -> original.getReferenceId() == null
                    ? List.of(original) : ledger.findByReferenceIdOrderByIdAsc(original.getReferenceId());
            case INTEREST, FEE -> throw new BankingException(
                    "Interest and fee postings from monthly processing cannot be reversed.");
            case GOAL_DEPOSIT, GOAL_WITHDRAWAL -> throw new BankingException(
                    "Reverse goal money from the Cards & Loans screen so the goal balance stays correct.");
            case LOAN_DISBURSEMENT, LOAN_REPAYMENT -> throw new BankingException(
                    "Loan postings cannot be reversed here. Repay or settle the loan from Cards & Loans.");
            case REVERSAL_CREDIT, REVERSAL_DEBIT -> throw new BankingException("A reversal entry cannot be reversed again.");
        };
        for (var leg : legs) {
            if (ledger.existsByReversalOfId(leg.getId())) {
                throw new BankingException("This transaction has already been reversed.");
            }
        }
        String note = reason == null || reason.isBlank() ? "Reversal" : "Reversal · " + reason.strip();
        if (note.length() > 160) throw new BankingException("Reversal reason exceeds 160 characters.");
        LocalDateTime time = LocalDateTime.now(clock);
        List<LedgerTransaction> reversals = new ArrayList<>();
        // Debit legs first so a transfer reversal never credits before it can debit.
        var ordered = legs.stream().sorted(Comparator.comparing(LedgerTransaction::getType,
                Comparator.comparing(t -> !t.isCredit()))).toList();
        for (var leg : ordered) {
            Account account = accounts.get(leg.getAccountId());
            TransactionType reversalType;
            if (leg.getType().isCredit()) {
                account.withdraw(leg.getAmount());
                reversalType = TransactionType.REVERSAL_DEBIT;
            } else {
                account.deposit(leg.getAmount());
                reversalType = TransactionType.REVERSAL_CREDIT;
            }
            reversals.add(ledger.save(new LedgerTransaction(account, reversalType, leg.getAmount(),
                    note + " of entry #" + leg.getId() + " (" + leg.getType() + ")",
                    time, leg.getReferenceId(), "Reversal", leg.getId())));
        }
        notifications.notify("Transaction reversed", reversals.size() + " compensating entr"
                + (reversals.size() == 1 ? "y" : "ies") + " posted. Original history is unchanged.", "Reversal");
        return List.copyOf(reversals);
    }

    /** Statement export (Astha / Chase e-statement download), as CSV text for the UI to save. */
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public String exportCsv(Long account, TransactionType type, LocalDate from, LocalDate to) {
        List<LedgerTransaction> rows = new ArrayList<>();
        int page = 0;
        Page<LedgerTransaction> batch;
        do {
            batch = history(account, type, from, to, page++, 1000);
            rows.addAll(batch.getContent());
        } while (batch.hasNext());
        Map<Long, String> numbers = new HashMap<>();
        accounts.list().forEach(a -> numbers.put(a.getId(), a.getAccountNumber()));
        StringBuilder csv = new StringBuilder("Date,Account,Type,Category,Description,Amount (BDT),Direction,Balance after (BDT),Reference\n");
        for (var row : rows) {
            csv.append(row.getPostedAt()).append(',')
                    .append(escape(numbers.getOrDefault(row.getAccountId(), ""))).append(',')
                    .append(escape(row.getType().toString())).append(',')
                    .append(escape(row.getCategory() == null ? "" : row.getCategory())).append(',')
                    .append(escape(row.getDescription())).append(',')
                    .append(row.getAmount().toPlainString()).append(',')
                    .append(row.getType().isCredit() ? "Credit" : "Debit").append(',')
                    .append(row.getBalanceAfter().toPlainString()).append(',')
                    .append(escape(row.getReferenceId() == null ? "" : row.getReferenceId()))
                    .append('\n');
        }
        return csv.toString();
    }

    private static String escape(String value) {
        return '"' + value.replace("\"", "\"\"") + '"';
    }
}
