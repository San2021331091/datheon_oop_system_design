package com.finora.domain;

public enum BeneficiaryType {
    BANK_ACCOUNT("Bank account"), MOBILE_WALLET("Mobile wallet"), BILLER("Biller / utility");

    private final String label;
    BeneficiaryType(String label) { this.label = label; }
    @Override public String toString() { return label; }
}
