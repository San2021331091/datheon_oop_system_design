package com.finora.service;

import com.finora.domain.*;
import com.finora.exception.BankingException;
import com.finora.repository.LedgerRepository;
import com.finora.repository.LoanRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/**
 * Demo personal loans (Citytouch / bKash instant loan style, simplified):
 * instant eligibility check, disbursement to the account, EMI repayment schedule.
 * Demo policy: 9.00% p.a. simple interest, 3-36 months, one active loan per account,
 * principal up to the higher of 50,000 BDT or 3x the balance, capped at 500,000 BDT.
 */
@Service
@Transactional(readOnly = true)
public class LoanService {
    public static final BigDecimal DEMO_RATE = new BigDecimal("0.09");
    public static final BigDecimal MIN_PRINCIPAL = new BigDecimal("1000.00");
    public static final BigDecimal MAX_PRINCIPAL = new BigDecimal("500000.00");

    private final LoanRepository loans;
    private final AccountService accounts;
    private final LedgerRepository ledger;
    private final NotificationService notifications;
    private final Clock clock;

    public LoanService(LoanRepository loans, AccountService accounts, LedgerRepository ledger,
                       NotificationService notifications, Clock clock) {
        this.loans = loans;
        this.accounts = accounts;
        this.ledger = ledger;
        this.notifications = notifications;
        this.clock = clock;
    }

    public List<Loan> list() { return loans.findAllByOrderByIdDesc(); }

    public Loan get(long id) {
        return loans.findById(id).orElseThrow(() -> new BankingException("Loan not found. Refresh and try again."));
    }

    public BigDecimal eligibilityLimit(Account account) {
        BigDecimal byBalance = account.getBalance().multiply(BigDecimal.valueOf(3));
        return MAX_PRINCIPAL.min(new BigDecimal("50000.00").max(byBalance));
    }

    @Transactional
    public Loan apply(long accountId, BigDecimal value, int termMonths) {
        BigDecimal principal = Money.positive(value);
        Account account = accounts.get(accountId);
        if (account.getStatus() != AccountStatus.ACTIVE) {
            throw new BankingException("Loans can only be taken on an active account.");
        }
        if (principal.compareTo(MIN_PRINCIPAL) < 0) {
            throw new BankingException("Minimum demo loan is " + MIN_PRINCIPAL + " BDT.");
        }
        if (loans.existsByAccountIdAndStatus(accountId, LoanStatus.ACTIVE)) {
            throw new BankingException("This account already has an active loan. Repay it before applying again.");
        }
        BigDecimal limit = eligibilityLimit(account);
        if (principal.compareTo(limit) > 0) {
            throw new BankingException("Requested amount exceeds the demo eligibility limit of " + limit + " BDT for this account.");
        }
        var loan = loans.save(new Loan(accountId, principal, DEMO_RATE, termMonths, LocalDateTime.now(clock)));
        account.deposit(principal);
        ledger.save(new LedgerTransaction(account, TransactionType.LOAN_DISBURSEMENT, principal,
                "Loan disbursement · " + termMonths + " months · EMI " + loan.getMonthlyPayment() + " BDT",
                LocalDateTime.now(clock), reference(), "Loan", null));
        notifications.notify("Loan disbursed", principal + " BDT credited to " + account.getAccountNumber()
                + ". Monthly payment " + loan.getMonthlyPayment() + " BDT, first due " + loan.getNextDueDate() + ".", "Loan");
        return loan;
    }

    @Transactional
    public LedgerTransaction repay(long loanId, BigDecimal value) {
        BigDecimal amount = Money.positive(value);
        Loan loan = get(loanId);
        if (amount.compareTo(loan.getOutstanding()) > 0) {
            throw new BankingException("Repayment exceeds the outstanding amount of " + loan.getOutstanding() + " BDT.");
        }
        Account account = accounts.get(loan.getAccountId());
        account.withdraw(amount);
        loan.repay(amount);
        var entry = ledger.save(new LedgerTransaction(account, TransactionType.LOAN_REPAYMENT, amount,
                "Loan repayment · outstanding " + loan.getOutstanding() + " BDT",
                LocalDateTime.now(clock), reference(), "Loan", null));
        notifications.notify(loan.getStatus() == LoanStatus.PAID_OFF ? "Loan paid off" : "Loan repayment",
                amount + " BDT repaid. Outstanding " + loan.getOutstanding() + " BDT.", "Loan");
        return entry;
    }

    private String reference() {
        return "LOAN-" + UUID.randomUUID().toString().replace("-", "").substring(0, 16).toUpperCase();
    }
}
