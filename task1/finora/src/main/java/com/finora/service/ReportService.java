package com.finora.service;

import com.finora.domain.*;
import com.finora.repository.LedgerRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import java.math.BigDecimal;
import java.time.*;
import java.util.*;

@Service
public class ReportService {
    private final AccountService accounts;
    private final LedgerRepository ledger;
    private final LedgerService history;
    private final Clock clock;

    public ReportService(AccountService accounts, LedgerRepository ledger, LedgerService history, Clock clock) {
        this.accounts = accounts;
        this.ledger = ledger;
        this.history = history;
        this.clock = clock;
    }

    public record Snapshot(List<Account> accounts, BigDecimal balance, Map<TransactionType, BigDecimal> totals,
                           SortedMap<YearMonth, BigDecimal> balances, List<LedgerTransaction> recent,
                           Map<String, BigDecimal> categorySpending) {}

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public Snapshot summary(int months) {
        if (months < 1 || months > 12) throw new IllegalArgumentException("Invalid chart period");
        var all = accounts.list();
        BigDecimal total = all.stream().map(Account::getBalance).reduce(Money.ZERO, BigDecimal::add);
        Map<TransactionType, BigDecimal> totals = new EnumMap<>(TransactionType.class);
        for (var type : TransactionType.values()) totals.put(type, Money.ZERO);
        for (var row : ledger.totals()) totals.put(row.getType(), row.getAmount());

        // Starting at today's balance, reverse each month's net movement to reconstruct prior closes.
        YearMonth current = YearMonth.now(clock);
        var flows = new HashMap<YearMonth, BigDecimal>();
        for (var row : ledger.monthlyFlows(current.minusMonths(months - 1).atDay(1).atStartOfDay())) {
            BigDecimal signed = row.getType().isCredit() ? row.getAmount() : row.getAmount().negate();
            flows.merge(YearMonth.of(row.getYr(), row.getMo()), signed, BigDecimal::add);
        }
        SortedMap<YearMonth, BigDecimal> balances = new TreeMap<>();
        BigDecimal running = total;
        for (int i = 0; i < months; i++) {
            YearMonth month = current.minusMonths(i);
            balances.put(month, running);
            running = running.subtract(flows.getOrDefault(month, Money.ZERO));
        }
        Map<String, BigDecimal> categories = new LinkedHashMap<>();
        var debitTypes = java.util.Arrays.stream(TransactionType.values()).filter(t -> !t.isCredit()).toList();
        for (var row : ledger.categoryTotals(debitTypes)) categories.put(row.getCategory(), row.getAmount());
        return new Snapshot(all, total, totals, balances, history.history(null, null, null, null, 0, 5).getContent(), categories);
    }
}
