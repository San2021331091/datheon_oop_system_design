package com.finora.service;

import com.finora.domain.AppUser;
import com.finora.domain.UserRole;
import com.finora.exception.BankingException;
import com.finora.repository.AppUserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import java.time.*;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * Admin login rules. Test passwords below exist only in this test; the app
 * itself has no default admin and stores BCrypt hashes only.
 */
class AuthServiceTest {
    private static final String PASSWORD = "Correct-Horse9";

    private final Map<String, AppUser> store = new HashMap<>();
    private final AppUserRepository users = mock(AppUserRepository.class);
    // Low strength keeps the suite fast; production uses 12 (FinoraApplication).
    private final BCryptPasswordEncoder encoder = new BCryptPasswordEncoder(4);
    private Instant now = Instant.parse("2026-12-29T12:00:00Z");
    private final Clock clock = new Clock() {
        @Override public ZoneId getZone() { return ZoneOffset.UTC; }
        @Override public Clock withZone(ZoneId zone) { return this; }
        @Override public Instant instant() { return now; }
    };
    private AuthService auth;

    @BeforeEach void setUp() {
        when(users.save(any(AppUser.class))).thenAnswer(invocation -> {
            AppUser user = invocation.getArgument(0);
            store.put(user.getUsername().toLowerCase(), user);
            return user;
        });
        when(users.findByUsernameLower(any())).thenAnswer(invocation ->
                Optional.ofNullable(store.get(invocation.getArgument(0))));
        when(users.existsByRole(UserRole.ADMIN)).thenAnswer(invocation ->
                store.values().stream().anyMatch(u -> u.getRole() == UserRole.ADMIN));
        when(users.existsByUsernameLower(any())).thenAnswer(invocation ->
                store.containsKey(invocation.getArgument(0)));
        when(users.findAllByOrderByCreatedAtAscUsernameAsc()).thenAnswer(invocation ->
                store.values().stream()
                        .sorted(java.util.Comparator.comparing(AppUser::getCreatedAt)
                                .thenComparing(AppUser::getUsername))
                        .toList());
        when(users.countByRoleAndEnabled(any(), any(Boolean.class))).thenAnswer(invocation ->
                store.values().stream()
                        .filter(u -> u.getRole() == invocation.getArgument(0)
                                && u.isEnabled() == (Boolean) invocation.getArgument(1))
                        .count());
        doAnswer(invocation -> {
            AppUser user = invocation.getArgument(0);
            store.remove(user.getUsername().toLowerCase());
            return null;
        }).when(users).delete(any(AppUser.class));
        auth = new AuthService(users, encoder, clock);
    }

    @Test void firstRunCreatesAdminWithBcryptHashOnly() {
        assertFalse(auth.hasAdmin());
        var created = auth.createAdmin("Vibe", PASSWORD, PASSWORD);
        assertEquals("Vibe", created.username());
        assertTrue(auth.hasAdmin());

        String hash = store.get("vibe").getPasswordHash();
        assertNotEquals(PASSWORD, hash);
        assertFalse(hash.contains(PASSWORD));
        assertTrue(hash.matches("^\\$2[aby]\\$\\d{2}\\$.{53}$"), hash);
        assertTrue(encoder.matches(PASSWORD, hash));
        assertFalse(encoder.matches("wrong password", hash));
    }

    @Test void setupIsAllowedOnlyOnceAndValidatesInput() {
        assertThrows(BankingException.class, () -> auth.createAdmin("ab", PASSWORD, PASSWORD));
        assertThrows(BankingException.class, () -> auth.createAdmin("bad name!", PASSWORD, PASSWORD));
        assertThrows(BankingException.class, () -> auth.createAdmin("admin", "short", "short"));
        assertThrows(BankingException.class, () -> auth.createAdmin("admin", PASSWORD, PASSWORD + "x"));
        auth.createAdmin("admin", PASSWORD, PASSWORD);
        // No second admin, and the same username (any case) is rejected too.
        assertThrows(BankingException.class, () -> auth.createAdmin("other", PASSWORD, PASSWORD));
        assertThrows(BankingException.class, () -> auth.createAdmin("ADMIN", PASSWORD, PASSWORD));
        assertEquals(1, store.size());
    }

    @Test void loginVerifiesCaseInsensitiveUsernameAndUpdatesLastLogin() {
        auth.createAdmin("Vibe", PASSWORD, PASSWORD);
        assertNull(store.get("vibe").getLastLoginAt());

        var wrongUser = assertThrows(BankingException.class, () -> auth.login("nobody", PASSWORD));
        var wrongPass = assertThrows(BankingException.class, () -> auth.login("vibe", "wrong password"));
        // Same message either way: does not reveal whether the username exists.
        assertEquals(wrongUser.getMessage(), wrongPass.getMessage());
        assertEquals(1, store.get("vibe").getFailedAttempts());

        var account = auth.login("VIBE", PASSWORD);
        assertEquals("Vibe", account.username());
        assertEquals(0, store.get("vibe").getFailedAttempts());
        assertEquals(LocalDateTime.ofInstant(now, ZoneOffset.UTC), store.get("vibe").getLastLoginAt());
    }

    @Test void fiveFailuresLockTheAccountUntilTheLockExpires() {
        auth.createAdmin("admin", PASSWORD, PASSWORD);
        for (int i = 1; i < AuthService.MAX_FAILED_ATTEMPTS; i++) {
            assertThrows(BankingException.class, () -> auth.login("admin", "wrong password"));
        }
        var locked = assertThrows(BankingException.class, () -> auth.login("admin", "wrong password"));
        assertTrue(locked.getMessage().contains("locked"), locked.getMessage());
        // Even the correct password is refused while locked.
        assertThrows(BankingException.class, () -> auth.login("admin", PASSWORD));

        now = now.plus(Duration.ofMinutes(AuthService.LOCK_MINUTES + 1));
        assertEquals("admin", auth.login("admin", PASSWORD).username());
        assertEquals(0, store.get("admin").getFailedAttempts());
        assertNull(store.get("admin").getLockedUntil());
    }

    @Test void changePasswordVerifiesCurrentAndRehashes() {
        auth.createAdmin("admin", PASSWORD, PASSWORD);
        String oldHash = store.get("admin").getPasswordHash();

        assertThrows(BankingException.class,
                () -> auth.changePassword("admin", "not the password", "New-Passw0rd!", "New-Passw0rd!"));
        assertThrows(BankingException.class,
                () -> auth.changePassword("admin", PASSWORD, PASSWORD, PASSWORD));
        assertThrows(BankingException.class,
                () -> auth.changePassword("admin", PASSWORD, "New-Passw0rd!", "New-Passw0rd?"));

        auth.changePassword("admin", PASSWORD, "New-Passw0rd!", "New-Passw0rd!");
        String newHash = store.get("admin").getPasswordHash();
        assertNotEquals(oldHash, newHash);
        assertTrue(newHash.matches("^\\$2[aby]\\$\\d{2}\\$.{53}$"), newHash);
        assertThrows(BankingException.class, () -> auth.login("admin", PASSWORD));
        assertEquals("admin", auth.login("admin", "New-Passw0rd!").username());
    }

    @Test void adminCanAddAnotherAdminWhoCanLogIn() {
        auth.createAdmin("boss", PASSWORD, PASSWORD);
        var added = auth.addAdmin("boss", "Second", "River-Pass9", "River-Pass9");
        assertEquals("Second", added.username());
        assertEquals("Active", added.status());
        // Stored as BCrypt hash only, and the new admin can log in (any case).
        String hash = store.get("second").getPasswordHash();
        assertTrue(hash.matches("^\\$2[aby]\\$\\d{2}\\$.{53}$"), hash);
        assertFalse(hash.contains("River-Pass9"));
        assertEquals("Second", auth.login("SECOND", "River-Pass9").username());
        // List shows both, without hashes.
        var list = auth.listAdmins("boss");
        assertEquals(2, list.size());
        assertTrue(list.stream().anyMatch(a -> a.username().equals("boss")));
        assertTrue(list.stream().anyMatch(a -> a.username().equals("Second")));
        // Duplicate username in any case is rejected.
        assertThrows(BankingException.class,
                () -> auth.addAdmin("boss", "SECOND", "Another-Pass9", "Another-Pass9"));
        assertThrows(BankingException.class,
                () -> auth.addAdmin("boss", "Boss", "Another-Pass9", "Another-Pass9"));
        assertEquals(2, store.size());
    }

    @Test void managementRequiresASignedInEnabledAdmin() {
        auth.createAdmin("boss", PASSWORD, PASSWORD);
        // Unknown / not-logged-in actor cannot manage admins at service level.
        assertThrows(BankingException.class, () -> auth.listAdmins(null));
        assertThrows(BankingException.class, () -> auth.listAdmins("ghost"));
        assertThrows(BankingException.class,
                () -> auth.addAdmin("ghost", "second", "River-Pass9", "River-Pass9"));
        assertThrows(BankingException.class, () -> auth.deleteAdmin(null, "boss"));
        // A disabled admin cannot manage either.
        auth.addAdmin("boss", "second", "River-Pass9", "River-Pass9");
        auth.setAdminEnabled("boss", "second", false);
        assertThrows(BankingException.class, () -> auth.listAdmins("second"));
        assertThrows(BankingException.class,
                () -> auth.addAdmin("second", "third", "Ocean-Pass9", "Ocean-Pass9"));
    }

    @Test void disableBlocksLoginAndEnableRestoresIt() {
        auth.createAdmin("boss", PASSWORD, PASSWORD);
        auth.addAdmin("boss", "second", "River-Pass9", "River-Pass9");
        auth.setAdminEnabled("boss", "second", false);
        assertEquals("Disabled", auth.listAdmins("boss").stream()
                .filter(a -> a.username().equals("second")).findFirst().orElseThrow().status());
        var rejected = assertThrows(BankingException.class,
                () -> auth.login("second", "River-Pass9"));
        // Same generic message as a wrong password: no extra detail leaked.
        assertEquals("Invalid username or password.", rejected.getMessage());
        auth.setAdminEnabled("boss", "second", true);
        assertEquals("second", auth.login("second", "River-Pass9").username());
    }

    @Test void cannotDeleteOrDisableYourselfOrTheLastEnabledAdmin() {
        auth.createAdmin("boss", PASSWORD, PASSWORD);
        // Sole admin: last-enabled rule protects the only way in.
        var disableLast = assertThrows(BankingException.class,
                () -> auth.setAdminEnabled("boss", "boss", false));
        assertTrue(disableLast.getMessage().contains("last enabled admin"), disableLast.getMessage());
        var deleteLast = assertThrows(BankingException.class,
                () -> auth.deleteAdmin("boss", "boss"));
        assertTrue(deleteLast.getMessage().contains("last enabled admin"), deleteLast.getMessage());
        // With a second admin, self-protection still applies.
        auth.addAdmin("boss", "second", "River-Pass9", "River-Pass9");
        assertThrows(BankingException.class, () -> auth.setAdminEnabled("boss", "BOSS", false));
        assertThrows(BankingException.class, () -> auth.deleteAdmin("boss", "boss"));
        assertEquals(2, store.size());
        // But deleting/disabling the other admin works.
        auth.setAdminEnabled("boss", "second", false);
        auth.deleteAdmin("boss", "second");
        assertEquals(1, store.size());
        assertEquals("boss", auth.login("boss", PASSWORD).username());
    }

    @Test void resetAnotherAdminsPassword() {
        auth.createAdmin("boss", PASSWORD, PASSWORD);
        auth.addAdmin("boss", "second", "River-Pass9", "River-Pass9");
        String oldHash = store.get("second").getPasswordHash();
        // Own password must go through changePassword (verifies current).
        assertThrows(BankingException.class,
                () -> auth.resetAdminPassword("boss", "boss", "Brand-New9!", "Brand-New9!"));
        assertThrows(BankingException.class,
                () -> auth.resetAdminPassword("boss", "second", "short", "short"));
        assertThrows(BankingException.class,
                () -> auth.resetAdminPassword("boss", "second", "Brand-New9!", "Different-9!"));
        auth.resetAdminPassword("boss", "second", "Brand-New9!", "Brand-New9!");
        String newHash = store.get("second").getPasswordHash();
        assertNotEquals(oldHash, newHash);
        assertTrue(newHash.matches("^\\$2[aby]\\$\\d{2}\\$.{53}$"), newHash);
        assertThrows(BankingException.class, () -> auth.login("second", "River-Pass9"));
        assertEquals("second", auth.login("second", "Brand-New9!").username());
    }

    @Test void passwordPolicyRejectsWeakPasswordsPerRule() {
        // Each candidate breaks exactly one rule (username "boss").
        String[][] weak = {
                {"Short1!", "at least 10"},                 // too short
                {"alllowercase1!", "uppercase"},            // no uppercase
                {"ALLUPPERCASE1!", "lowercase"},            // no lowercase
                {"NoDigitsHere!", "digit"},                 // no digit
                {"NoSpecial123", "special"},                // no special character
                {"Boss-Password9", "must not contain"},     // contains username
        };
        for (String[] candidate : weak) {
            var failure = assertThrows(BankingException.class,
                    () -> auth.createAdmin("boss", candidate[0], candidate[0]),
                    candidate[0]);
            assertTrue(failure.getMessage().toLowerCase().contains(candidate[1]),
                    candidate[0] + " -> " + failure.getMessage());
        }
        // Confirm mismatch, and a compliant password passes.
        assertThrows(BankingException.class,
                () -> auth.createAdmin("boss", "Strong-Pass9", "Strong-Pass8"));
        auth.createAdmin("boss", "Strong-Pass9", "Strong-Pass9");
        // Policy also applies to add-admin, reset and change-password.
        assertThrows(BankingException.class,
                () -> auth.addAdmin("boss", "second", "weakpass", "weakpass"));
        auth.addAdmin("boss", "second", "River-Pass9", "River-Pass9");
        assertThrows(BankingException.class,
                () -> auth.resetAdminPassword("boss", "second", "weakpass", "weakpass"));
        assertThrows(BankingException.class,
                () -> auth.changePassword("boss", "Strong-Pass9", "weakpass", "weakpass"));
    }

    @Test void forgotPasswordSetsNewPasswordAndClearsLockout() {
        auth.createAdmin("Vibe", PASSWORD, PASSWORD);
        // Lock the account with five failures first.
        for (int i = 0; i < AuthService.MAX_FAILED_ATTEMPTS; i++) {
            assertThrows(BankingException.class, () -> auth.login("vibe", "wrong password"));
        }
        assertTrue(store.get("vibe").isLocked(LocalDateTime.ofInstant(now, ZoneOffset.UTC)));
        String oldHash = store.get("vibe").getPasswordHash();

        // Direct reset from the login screen (any-case username), no old password.
        String canonical = auth.forgotPassword("VIBE", "Brand-New9!", "Brand-New9!");
        assertEquals("Vibe", canonical);
        String newHash = store.get("vibe").getPasswordHash();
        assertNotEquals(oldHash, newHash);
        assertTrue(newHash.matches("^\\$2[aby]\\$\\d{2}\\$.{53}$"), newHash);
        assertFalse(newHash.contains("Brand-New9!"));
        // Lockout and failed attempts cleared; old password dead, new one works.
        assertEquals(0, store.get("vibe").getFailedAttempts());
        assertNull(store.get("vibe").getLockedUntil());
        assertThrows(BankingException.class, () -> auth.login("vibe", PASSWORD));
        assertEquals("Vibe", auth.login("vibe", "Brand-New9!").username());
    }

    @Test void forgotPasswordRejectsUnknownDisabledWeakAndMismatched() {
        auth.createAdmin("boss", PASSWORD, PASSWORD);
        auth.addAdmin("boss", "second", "River-Pass9", "River-Pass9");
        // Unknown username: friendly error, nothing changes.
        var unknown = assertThrows(BankingException.class,
                () -> auth.forgotPassword("ghost", "Brand-New9!", "Brand-New9!"));
        assertTrue(unknown.getMessage().contains("No admin account"), unknown.getMessage());
        // Weak password and confirm mismatch rejected by policy.
        assertThrows(BankingException.class,
                () -> auth.forgotPassword("boss", "weakpass", "weakpass"));
        assertThrows(BankingException.class,
                () -> auth.forgotPassword("boss", "Brand-New9!", "Different-9!"));
        assertThrows(BankingException.class,
                () -> auth.forgotPassword("boss", "Boss-Password9", "Boss-Password9"));
        assertEquals("boss", auth.login("boss", PASSWORD).username());
        // Disabled admin cannot use forgot-password; another admin must help.
        auth.setAdminEnabled("boss", "second", false);
        var disabled = assertThrows(BankingException.class,
                () -> auth.forgotPassword("second", "Brand-New9!", "Brand-New9!"));
        assertTrue(disabled.getMessage().contains("disabled"), disabled.getMessage());
        auth.setAdminEnabled("boss", "second", true);
        assertEquals("second", auth.login("second", "River-Pass9").username());
    }

    @Test void existingWeakPasswordStillLogsIn() {
        // Admin created before the policy existed (8-char password): login
        // must keep working; the policy only applies when setting a password.
        AppUser legacy = new AppUser("legacy", encoder.encode("oldpass8"),
                UserRole.ADMIN, LocalDateTime.ofInstant(now, ZoneOffset.UTC));
        store.put("legacy", legacy);
        assertEquals("legacy", auth.login("legacy", "oldpass8").username());
    }
}
