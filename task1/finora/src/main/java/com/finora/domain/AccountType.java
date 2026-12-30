package com.finora.domain;

public enum AccountType {
    SAVINGS("Savings"), CHECKING("Checking"), HIGH_YIELD("High-Yield");

    private final String label;
    AccountType(String label) { this.label = label; }

    @Override public String toString() { return label; }
}
