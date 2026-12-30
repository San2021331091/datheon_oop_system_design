package com.finora.domain;

import com.finora.exception.BankingException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class AccountTest {
    private static final LocalDateTime NOW = LocalDateTime.of(2026, 1, 1, 0, 0);
    private static BigDecimal bd(String value) { return new BigDecimal(value); }
    private final Account savings = new SavingsAccount("A", "Demo", NOW, bd("0.06"), bd("100"));
    private final Account checking = new CheckingAccount("B", "Demo", NOW, bd("50"), bd("5"));
    private final Account yieldAccount = new HighYieldAccount("C", "Demo", NOW, bd("0.12"), bd("1000"));

    @Test void roundsHalfEvenBeforePosting() {
        savings.deposit(bd("100.025"));
        assertEquals(bd("100.02"), savings.getBalance());
        savings.deposit(bd("0.015"));
        assertEquals(bd("100.04"), savings.getBalance());
    }

    @ParameterizedTest @NullSource @ValueSource(strings = {"0", "-1", "0.005", "100000000000000000"})
    void invalidAmountsNeverChangeBalance(BigDecimal invalid) {
        savings.deposit(bd("200"));
        assertThrows(BankingException.class, () -> savings.deposit(invalid));
        assertThrows(BankingException.class, () -> savings.withdraw(invalid));
        assertEquals(bd("200.00"), savings.getBalance());
    }

    @Test void savingsCanReachButNotCrossMinimum() {
        savings.deposit(bd("150"));
        savings.withdraw(bd("50"));
        assertThrows(BankingException.class, () -> savings.withdraw(bd("0.01")));
        assertEquals(bd("100.00"), savings.getBalance());
    }

    @Test void feeAndWithdrawalShareTheOverdraftBoundary() {
        checking.withdraw(bd("45"));
        assertEquals(bd("5.00"), checking.deductFees());
        assertEquals(bd("-50.00"), checking.getBalance());
        assertThrows(BankingException.class, checking::deductFees);
        assertThrows(BankingException.class, () -> checking.preview(YearMonth.of(2026, 1)));
        assertThrows(BankingException.class, () -> checking.withdraw(bd("0.01")));
        assertEquals(bd("-50.00"), checking.getBalance());
    }

    @Test void highYieldEligibilityIncludesTheThreshold() {
        yieldAccount.deposit(bd("999.99"));
        yieldAccount.accrueInterest();
        assertEquals(bd("999.99"), yieldAccount.getBalance());
        yieldAccount.deposit(bd("0.01"));
        yieldAccount.accrueInterest();
        assertEquals(bd("1010.00"), yieldAccount.getBalance());
        assertThrows(BankingException.class, () -> yieldAccount.withdraw(bd("1010.01")));
    }

    @Test void monthlyQuotesMatchDispatchedInterestAndFees() {
        for (Account account : List.of(savings, checking, yieldAccount)) {
            account.deposit(bd("1000"));
            var quote = account.preview(YearMonth.of(2026, 1));
            account.accrueInterest();
            assertEquals(quote.fee(), account.deductFees());
            assertEquals(quote.resultingBalance(), account.getBalance());
        }
        assertEquals(bd("1005.00"), savings.getBalance());
        assertEquals(bd("995.00"), checking.getBalance());
        assertEquals(bd("1010.00"), yieldAccount.getBalance());
    }

    @Test void inactiveAccountsRejectAllPostings() {
        savings.freeze();
        checking.close();
        for (Account account : List.of(savings, checking)) {
            assertThrows(BankingException.class, () -> account.deposit(BigDecimal.ONE));
            assertThrows(BankingException.class, () -> account.withdraw(BigDecimal.ONE));
            assertThrows(BankingException.class, account::accrueInterest);
            assertThrows(BankingException.class, account::deductFees);
        }
    }

    @Test void aDepositCannotOverflowTheDatabaseColumn() {
        checking.deposit(bd("99999999999999999.99"));
        assertThrows(BankingException.class, () -> checking.deposit(bd("0.01")));
        assertEquals(bd("99999999999999999.99"), checking.getBalance());
    }

    @Test void validatesPoliciesAndHolder() {
        assertThrows(BankingException.class, () -> new SavingsAccount("A", "Demo", NOW, bd("1.01"), bd("1")));
        assertThrows(BankingException.class, () -> new CheckingAccount("A", "Demo", NOW, bd("-1"), bd("1")));
        assertThrows(BankingException.class, () -> new HighYieldAccount("A", "Demo", NOW, bd("0.1"), null));
        assertThrows(BankingException.class, () -> new CheckingAccount("A", "  ", NOW, bd("0"), bd("0")));
    }
}
