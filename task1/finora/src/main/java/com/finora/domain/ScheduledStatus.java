package com.finora.domain;

public enum ScheduledStatus {
    ACTIVE("Active"), CANCELLED("Cancelled"), COMPLETED("Completed");

    private final String label;
    ScheduledStatus(String label) { this.label = label; }
    @Override public String toString() { return label; }
}
