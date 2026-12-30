package com.finora.service;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Locale;

/**
 * Banking-grade password policy, enforced in {@link AuthService} whenever a
 * password is SET (first-run setup, add admin, admin reset, change
 * password) and shown as a live checklist in the forms. It is deliberately
 * NOT applied at login, so an admin created under an older, weaker policy
 * can still sign in.
 */
public final class PasswordPolicy {
    public static final int MIN_LENGTH = 10;
    /** BCrypt only uses the first 72 bytes; longer is rejected, not truncated. */
    public static final int MAX_BYTES = 72;

    private PasswordPolicy() {}

    /** One policy rule and whether the candidate password satisfies it. */
    public record Check(String label, boolean passed) {}

    /**
     * Evaluates every rule. {@code confirm} may be null when the form has no
     * confirmation field yet; pass an empty string to require a match.
     */
    public static List<Check> evaluate(String username, String password, String confirm) {
        String value = password == null ? "" : password;
        String name = username == null ? "" : username.trim();
        return List.of(
                new Check("At least " + MIN_LENGTH + " characters",
                        value.length() >= MIN_LENGTH),
                new Check("One uppercase letter (A-Z)",
                        value.chars().anyMatch(Character::isUpperCase)),
                new Check("One lowercase letter (a-z)",
                        value.chars().anyMatch(Character::isLowerCase)),
                new Check("One digit (0-9)",
                        value.chars().anyMatch(Character::isDigit)),
                new Check("One special character (e.g. ! @ # $ %)",
                        value.chars().anyMatch(c -> !Character.isLetterOrDigit(c))),
                new Check("Does not contain the username",
                        name.length() < 3 || !value.toLowerCase(Locale.ROOT)
                                .contains(name.toLowerCase(Locale.ROOT))),
                new Check("Confirmation matches",
                        confirm != null && value.equals(confirm) && !value.isEmpty()));
    }

    public static boolean isValid(String username, String password, String confirm) {
        return evaluate(username, password, confirm).stream().allMatch(Check::passed)
                && password != null
                && password.getBytes(StandardCharsets.UTF_8).length <= MAX_BYTES;
    }

    /** First failed rule as a friendly message, or null when the password passes. */
    public static String firstFailure(String username, String password, String confirm) {
        if (password != null
                && password.getBytes(StandardCharsets.UTF_8).length > MAX_BYTES) {
            return "Password is too long. Please use a shorter password.";
        }
        for (Check check : evaluate(username, password, confirm)) {
            if (!check.passed()) {
                return switch (check.label()) {
                    case "Confirmation matches" ->
                            "Passwords do not match. Type the same password twice.";
                    case "Does not contain the username" ->
                            "Password must not contain the username.";
                    default -> "Password must include: " + check.label().toLowerCase(Locale.ROOT) + ".";
                };
            }
        }
        return null;
    }
}
