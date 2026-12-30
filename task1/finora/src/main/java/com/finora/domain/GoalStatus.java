package com.finora.domain;

public enum GoalStatus {
    ACTIVE("Active"), COMPLETED("Completed"), CANCELLED("Cancelled");

    private final String label;
    GoalStatus(String label) { this.label = label; }
    @Override public String toString() { return label; }
}
