package com.finora.domain;

public enum TransactionType {
    DEPOSIT("Deposit", true), WITHDRAWAL("Withdrawal", false),
    INTEREST("Interest", true), FEE("Fee", false),
    TRANSFER_IN("Transfer in", true), TRANSFER_OUT("Transfer out", false),
    BILL_PAYMENT("Bill payment", false), CARD_PAYMENT("Card payment", false),
    GOAL_DEPOSIT("Goal deposit", false), GOAL_WITHDRAWAL("Goal withdrawal", true),
    LOAN_DISBURSEMENT("Loan disbursement", true), LOAN_REPAYMENT("Loan repayment", false),
    REVERSAL_CREDIT("Reversal credit", true), REVERSAL_DEBIT("Reversal debit", false);

    private final String label;
    private final boolean credit;

    TransactionType(String label, boolean credit) {
        this.label = label;
        this.credit = credit;
    }

    public boolean isCredit() { return credit; }
    @Override public String toString() { return label; }
}
