package com.finora.domain;

import com.finora.exception.BankingException;
import org.junit.jupiter.api.Test;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.*;

class BankingProductsTest {
    private static final LocalDateTime NOW = LocalDateTime.of(2026, 1, 1, 9, 0);
    private static BigDecimal bd(String value) { return new BigDecimal(value); }

    @Test void accountFreezeUnfreezeAndCloseRules() {
        var account = new CheckingAccount("A", "Demo", NOW, bd("0"), bd("0"));
        account.freeze();
        assertThrows(BankingException.class, () -> account.deposit(BigDecimal.ONE));
        account.unfreeze();
        account.deposit(bd("10"));
        assertThrows(BankingException.class, account::close);
        account.withdraw(bd("10"));
        account.freeze();
        account.close();
        assertEquals(AccountStatus.CLOSED, account.getStatus());
        assertThrows(BankingException.class, account::unfreeze);
    }

    @Test void beneficiaryReferenceIsMaskedAndDeactivationBlocksPayment() {
        var beneficiary = new Beneficiary("Home electricity", BeneficiaryType.BILLER,
                "Demo Electric", "DEMO-BILL-4821", NOW);
        assertEquals("••••4821", beneficiary.maskedReference());
        beneficiary.ensurePayable();
        beneficiary.deactivate();
        assertThrows(BankingException.class, beneficiary::ensurePayable);
        assertThrows(BankingException.class, beneficiary::deactivate);
    }

    @Test void scheduledPaymentAdvancesAndCompletes() {
        var payment = new ScheduledPayment(1L, null, 2L, bd("1500"), "Electricity", "Electricity",
                PaymentFrequency.MONTHLY, LocalDate.of(2026, 1, 31), LocalDate.of(2026, 3, 31), NOW);
        assertFalse(payment.isDue(LocalDate.of(2026, 1, 30)));
        assertTrue(payment.isDue(LocalDate.of(2026, 1, 31)));
        payment.markRun(NOW);
        assertEquals(LocalDate.of(2026, 2, 28), payment.getNextDueDate());
        payment.markFailed("Insufficient funds");
        assertEquals(ScheduledStatus.ACTIVE, payment.getStatus());
        assertEquals("Insufficient funds", payment.getLastError());
        payment.markRun(NOW);
        assertEquals(LocalDate.of(2026, 3, 31), payment.getNextDueDate()); // monthly day 31 preserved after Feb 28
        payment.markRun(NOW);
        assertEquals(ScheduledStatus.COMPLETED, payment.getStatus());
        assertThrows(BankingException.class, () -> new ScheduledPayment(1L, 1L, null, bd("1"), "", null,
                PaymentFrequency.WEEKLY, LocalDate.now(), null, NOW));
        assertThrows(BankingException.class, () -> new ScheduledPayment(1L, null, null, bd("1"), "", null,
                PaymentFrequency.WEEKLY, LocalDate.now(), null, NOW));
    }

    @Test void cardControlsEnforceStatusExpiryAndDailyLimit() {
        var card = new BankCard(1L, "Demo", "4821", bd("1000"), LocalDate.of(2029, 1, 31), NOW);
        assertEquals("•••• •••• •••• 4821", card.maskedNumber());
        assertEquals(CardStatus.INACTIVE, card.getStatus());
        assertThrows(BankingException.class, () -> card.authorize(bd("1"), LocalDate.of(2026, 1, 1)));
        assertThrows(BankingException.class, card::freeze);
        card.activate();
        assertEquals(CardStatus.ACTIVE, card.getStatus());
        assertThrows(BankingException.class, card::activate);
        card.authorize(bd("700"), LocalDate.of(2026, 1, 1));
        assertThrows(BankingException.class, () -> card.authorize(bd("301"), LocalDate.of(2026, 1, 1)));
        card.authorize(bd("300"), LocalDate.of(2026, 1, 1));
        // A new day resets the daily spend.
        card.authorize(bd("1000"), LocalDate.of(2026, 1, 2));
        card.freeze();
        assertThrows(BankingException.class, () -> card.authorize(bd("1"), LocalDate.of(2026, 1, 3)));
        card.unfreeze();
        card.setDailyLimit(bd("500"));
        assertThrows(BankingException.class, () -> card.authorize(bd("501"), LocalDate.of(2026, 1, 3)));
        assertThrows(BankingException.class, () -> card.authorize(bd("1"), LocalDate.of(2029, 2, 1)));
        card.block();
        assertThrows(BankingException.class, card::unfreeze);
        card.unblock();
        assertEquals(CardStatus.ACTIVE, card.getStatus());
        assertThrows(BankingException.class, card::unblock);
        card.block();
        assertThrows(BankingException.class, () -> card.setDailyLimit(bd("10")));
    }

    @Test void goalProgressCompletionAndWithdrawal() {
        var goal = new SavingsGoal(1L, "Emergency fund", bd("1000"), null, NOW);
        assertFalse(goal.contribute(bd("400")));
        assertEquals(40, goal.progressPercent());
        assertTrue(goal.contribute(bd("600")));
        assertEquals(GoalStatus.COMPLETED, goal.getStatus());
        goal.withdraw(bd("250"));
        assertEquals(GoalStatus.ACTIVE, goal.getStatus());
        assertThrows(BankingException.class, () -> goal.withdraw(bd("751")));
        assertThrows(BankingException.class, goal::cancel);
        goal.withdraw(bd("750"));
        goal.cancel();
        assertThrows(BankingException.class, () -> goal.contribute(bd("1")));
    }

    @Test void loanQuoteAndRepaymentSchedule() {
        var loan = new Loan(1L, bd("12000"), bd("0.09"), 12, NOW);
        assertEquals(bd("1080.00"), loan.totalInterest());
        assertEquals(bd("13080.00"), loan.getTotalPayable());
        assertEquals(bd("1090.00"), loan.getMonthlyPayment());
        assertEquals(LocalDate.of(2026, 2, 1), loan.getNextDueDate());
        assertThrows(BankingException.class, () -> loan.repay(bd("13080.01")));
        loan.repay(bd("1090"));
        assertEquals(bd("11990.00"), loan.getOutstanding());
        assertEquals(1, loan.getPaymentsMade());
        loan.repay(bd("11990"));
        assertEquals(LoanStatus.PAID_OFF, loan.getStatus());
        assertThrows(BankingException.class, () -> loan.repay(bd("1")));
        assertThrows(BankingException.class, () -> new Loan(1L, bd("1000"), bd("0.09"), 2, NOW));
    }
}
