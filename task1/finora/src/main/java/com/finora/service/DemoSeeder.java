package com.finora.service;

import com.finora.config.Policies;
import com.finora.domain.*;
import com.finora.repository.*;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import java.math.BigDecimal;
import java.time.*;

@Component
@ConditionalOnProperty(name = "finora.seed-demo", havingValue = "true")
public class DemoSeeder implements ApplicationRunner {
    private final AccountRepository accounts;
    private final Policies policies;
    private final TransactionService transactions;
    private final MonthlyProcessingService monthly;
    private final Clock clock;
    private final BeneficiaryRepository beneficiaries;
    private final BankCardRepository cards;
    private final SavingsGoalRepository goals;
    private final ScheduledPaymentRepository scheduled;
    private final NotificationRepository notifications;

    public DemoSeeder(AccountRepository accounts, Policies policies, TransactionService transactions,
                      MonthlyProcessingService monthly, Clock clock, BeneficiaryRepository beneficiaries,
                      BankCardRepository cards, SavingsGoalRepository goals,
                      ScheduledPaymentRepository scheduled, NotificationRepository notifications) {
        this.accounts = accounts;
        this.policies = policies;
        this.transactions = transactions;
        this.monthly = monthly;
        this.clock = clock;
        this.beneficiaries = beneficiaries;
        this.cards = cards;
        this.goals = goals;
        this.scheduled = scheduled;
        this.notifications = notifications;
    }

    @Override @Transactional
    public void run(ApplicationArguments args) {
        if (accounts.count() != 0) {
            seedProductsIfEmpty();
            return;
        }
        LocalDateTime first = YearMonth.now(clock).minusMonths(5).atDay(2).atTime(9, 0);
        Account savings = create(AccountType.SAVINGS, "FN-1001", "Rina Das", first);
        Account checking = create(AccountType.CHECKING, "FN-1002", "Omar Khan", first);
        Account highYield = create(AccountType.HIGH_YIELD, "FN-1003", "Nila Roy", first);
        deposit(savings, "56000", first.plusHours(1));
        deposit(checking, "38000", first.plusHours(2));
        deposit(highYield, "32000", first.plusHours(3));
        for (int i = 0; i < 5; i++) {
            LocalDateTime date = first.plusMonths(i);
            if (i > 0) {
                deposit(savings, "16500", date);
                deposit(highYield, "12000", date.plusDays(4));
                deposit(checking, "20500", date.plusDays(9));
            }
            transactions.post(checking, TransactionType.WITHDRAWAL, new BigDecimal("7500"),
                    "Demo expenses", date.plusDays(14));
            monthly.apply(checking, date.plusDays(22));
            monthly.apply(savings, date.plusDays(22).plusHours(1));
            monthly.apply(highYield, date.plusDays(22).plusHours(2));
        }
        deposit(savings, "14500", YearMonth.now(clock).atDay(1).atStartOfDay());
        seedProductsIfEmpty();
    }

    /**
     * Demo beneficiaries, card, goal, standing instruction and welcome alert.
     * Each table is seeded only while empty, so upgrading an existing demo
     * database adds the new products without touching existing money or history.
     */
    private void seedProductsIfEmpty() {
        var all = accounts.findAllByOrderById();
        if (all.isEmpty()) return;
        LocalDateTime now = LocalDateTime.now(clock);
        Account first = all.getFirst();
        Account checking = all.stream().filter(a -> a.type() == AccountType.CHECKING).findFirst().orElse(first);
        Account savings = all.stream().filter(a -> a.type() == AccountType.SAVINGS).findFirst().orElse(first);
        Beneficiary electricity = null;
        if (beneficiaries.count() == 0) {
            electricity = beneficiaries.save(new Beneficiary("Home electricity", BeneficiaryType.BILLER,
                    "Demo Electric (DESCO-style)", "DEMO-BILL-4821", now));
            beneficiaries.save(new Beneficiary("Demo internet", BeneficiaryType.BILLER,
                    "Demo Broadband", "DEMO-NET-1934", now));
            beneficiaries.save(new Beneficiary("Arif Chowdhury", BeneficiaryType.BANK_ACCOUNT,
                    "Demo Bank", "DEMO-AC-7782", now));
            beneficiaries.save(new Beneficiary("Maya Islam", BeneficiaryType.MOBILE_WALLET,
                    "Demo Wallet", "DEMO-WALLET-5510", now));
        } else {
            electricity = beneficiaries.findAllByOrderByName().stream()
                    .filter(b -> b.getType() == BeneficiaryType.BILLER).findFirst().orElse(null);
        }
        if (cards.count() == 0 && checking.getStatus() == AccountStatus.ACTIVE) {
            var demoCard = new BankCard(checking.getId(), checking.getAccountHolderName(), "4821",
                    new BigDecimal("20000.00"), YearMonth.now(clock).plusYears(3).atEndOfMonth(), now);
            demoCard.activate();
            cards.save(demoCard);
        }
        if (goals.count() == 0) {
            goals.save(new SavingsGoal(savings.getId(), "Emergency fund", new BigDecimal("100000.00"),
                    LocalDate.now(clock).plusMonths(10), now));
        }
        if (scheduled.count() == 0 && electricity != null) {
            scheduled.save(new ScheduledPayment(checking.getId(), null, electricity.getId(),
                    new BigDecimal("1500.00"), "Monthly electricity bill", "Electricity",
                    PaymentFrequency.MONTHLY, LocalDate.now(clock).plusDays(7), null, now));
        }
        if (notifications.count() == 0) {
            notifications.save(new AppNotification("Welcome to Finora",
                    "Demo data only. Try Payments for transfers and bills, Cards & Loans for card controls, goals and loans.",
                    "Welcome", now));
        }
    }

    private Account create(AccountType type, String number, String name, LocalDateTime time) {
        return accounts.save(policies.open(type, number, name, time));
    }

    private void deposit(Account account, String value, LocalDateTime time) {
        transactions.post(account, TransactionType.DEPOSIT, new BigDecimal(value), "Demo funding", time);
    }
}
