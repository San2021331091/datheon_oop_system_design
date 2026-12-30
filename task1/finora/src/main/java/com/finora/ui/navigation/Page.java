package com.finora.ui.navigation;

import org.kordamp.ikonli.bootstrapicons.BootstrapIcons;
import static org.kordamp.ikonli.bootstrapicons.BootstrapIcons.*;

public enum Page {
    DASHBOARD("Dashboard", HOUSE_FILL),
    ACCOUNTS("Accounts", CREDIT_CARD_2_FRONT_FILL),
    TRANSACTIONS("Transactions", ARROW_LEFT_RIGHT),
    PAYMENTS("Payments", WALLET_FILL),
    PRODUCTS("Cards & Loans", CREDIT_CARD_FILL),
    LEDGER("Ledger History", JOURNAL_TEXT),
    REPORTS("Reports", BAR_CHART_FILL),
    MONTHLY("Monthly Processing", CALENDAR_CHECK_FILL),
    ALERTS("Alerts", BELL),
    SETTINGS("Settings", GEAR_FILL);

    public final String label;
    public final BootstrapIcons icon;

    Page(String label, BootstrapIcons icon) {
        this.label = label;
        this.icon = icon;
    }
}
