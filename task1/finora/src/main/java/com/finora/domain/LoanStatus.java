package com.finora.domain;

public enum LoanStatus {
    ACTIVE("Active"), PAID_OFF("Paid off");

    private final String label;
    LoanStatus(String label) { this.label = label; }
    @Override public String toString() { return label; }
}
