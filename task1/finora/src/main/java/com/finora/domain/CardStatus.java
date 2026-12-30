package com.finora.domain;

public enum CardStatus {
    INACTIVE("Inactive"), ACTIVE("Active"), FROZEN("Frozen"), BLOCKED("Blocked");

    private final String label;
    CardStatus(String label) { this.label = label; }
    @Override public String toString() { return label; }
}
