package com.finora.service;

import com.finora.exception.BankingException;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Admin-only factory reset of all banking data ("Remove Demo Data" in
 * Settings). Deletes every account, ledger entry, card, goal, loan,
 * scheduled payment, beneficiary and notification in one transaction,
 * while keeping admin users (app_users) so the signed-in admin stays
 * logged in. Demo seeding is off by default, so the data does not come
 * back on restart.
 *
 * <p>Ledger history stays append-only for normal operations: the V1
 * trigger rejects UPDATE/DELETE on ledger_transactions. A deliberate
 * whole-table reset uses TRUNCATE instead, which the row-level trigger
 * does not intercept and which PostgreSQL runs transactionally. No
 * trigger is disabled and normal history protection is unchanged.
 */
@Service
public class DataResetService {
    public static final String CONFIRMATION = "DELETE";

    private final AuthService auth;
    private final String schema;
    @PersistenceContext private EntityManager entityManager;

    public DataResetService(AuthService auth,
            @Value("${spring.jpa.properties.hibernate.default_schema:public}") String schema) {
        this.auth = auth;
        // Identifier only; it is interpolated into native SQL below.
        this.schema = schema != null && schema.matches("[A-Za-z_][A-Za-z0-9_]*")
                ? schema : "public";
    }

    private String table(String name) {
        return "\"" + schema + "\".\"" + name + "\"";
    }

    /** Row counts removed, for the confirmation message. */
    public record ResetResult(long accounts, long ledgerEntries, long cards, long goals,
                              long loans, long scheduledPayments, long beneficiaries,
                              long notifications) {
        public long total() {
            return accounts + ledgerEntries + cards + goals + loans
                    + scheduledPayments + beneficiaries + notifications;
        }
    }

    @Transactional
    public ResetResult removeAllBankingData(String actorUsername, String confirmation) {
        auth.requireAdmin(actorUsername);
        if (!CONFIRMATION.equals(confirmation == null ? "" : confirmation.trim())) {
            throw new BankingException(
                    "Type DELETE exactly to confirm removing all banking data. Nothing was deleted.");
        }
        ResetResult result = new ResetResult(
                count("accounts"), count("ledger_transactions"), count("bank_cards"),
                count("savings_goals"), count("loans"), count("scheduled_payments"),
                count("beneficiaries"), count("notifications"));
        // FK-safe order: children of accounts/beneficiaries first.
        delete("scheduled_payments");
        delete("bank_cards");
        delete("savings_goals");
        delete("loans");
        delete("notifications");
        delete("beneficiaries");
        // Whole-table reset only: bypasses the row-level append-only trigger
        // without disabling it. Normal DELETE/UPDATE on history still fails.
        entityManager.createNativeQuery(
                "TRUNCATE TABLE " + table("ledger_transactions") + " RESTART IDENTITY").executeUpdate();
        delete("accounts");
        entityManager.clear();
        return result;
    }

    private long count(String table) {
        Object value = entityManager.createNativeQuery("SELECT count(*) FROM " + table(table))
                .getSingleResult();
        return ((Number) value).longValue();
    }

    private void delete(String table) {
        entityManager.createNativeQuery("DELETE FROM " + table(table)).executeUpdate();
    }
}
