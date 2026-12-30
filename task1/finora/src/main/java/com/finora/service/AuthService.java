package com.finora.service;

import com.finora.domain.AppUser;
import com.finora.domain.UserRole;
import com.finora.exception.BankingException;
import com.finora.repository.AppUserRepository;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;

/**
 * Admin authentication. Passwords are verified against a BCrypt hash
 * (spring-security-crypto only — no web security stack in this non-web app);
 * plaintext passwords are never stored, logged or returned.
 *
 * <p>There is no default admin: the first launch creates the account through
 * {@link #createAdmin}. After that, a signed-in admin can add, disable,
 * delete and reset passwords for further admins from Settings; the rules
 * (never yourself, never the last enabled admin) are enforced here, not
 * only in the UI. Login failures are counted in the database and the
 * account locks temporarily after {@link #MAX_FAILED_ATTEMPTS} failures.
 */
@Service
public class AuthService {
    public static final int MAX_FAILED_ATTEMPTS = 5;
    public static final long LOCK_MINUTES = 15;
    public static final int MIN_PASSWORD_LENGTH = PasswordPolicy.MIN_LENGTH;

    private final AppUserRepository users;
    private final BCryptPasswordEncoder encoder;
    private final Clock clock;
    /** Compared against when the username does not exist, so response timing
     *  does not reveal whether an account exists. Not a real credential. */
    private final String timingDummyHash;

    public AuthService(AppUserRepository users, BCryptPasswordEncoder encoder, Clock clock) {
        this.users = users;
        this.encoder = encoder;
        this.clock = clock;
        this.timingDummyHash = encoder.encode("finora-timing-dummy");
    }

    /** What the UI may know about the signed-in admin — never the hash. */
    public record AdminAccount(String username, UserRole role, LocalDateTime lastLoginAt) {}

    /**
     * One row of the Settings admin list — never the password or its hash.
     * Status is derived for display: Disabled, Locked, or Active.
     */
    public record AdminSummary(String username, UserRole role, boolean enabled, boolean locked,
                               LocalDateTime createdAt, LocalDateTime lastLoginAt) {
        public String status() {
            if (!enabled) return "Disabled";
            return locked ? "Locked" : "Active";
        }
    }

    @Transactional(readOnly = true)
    public boolean hasAdmin() {
        return users.existsByRole(UserRole.ADMIN);
    }

    /**
     * First-run setup. Allowed only while no admin exists; afterwards the
     * login screen is the only way in.
     */
    @Transactional
    public AdminAccount createAdmin(String username, String password, String confirmPassword) {
        String name = validateUsername(username);
        validateNewPassword(name, password, confirmPassword);
        if (users.existsByRole(UserRole.ADMIN)) {
            throw new BankingException("An admin account already exists. Please log in.");
        }
        if (users.existsByUsernameLower(name.toLowerCase(Locale.ROOT))) {
            throw new BankingException("That username is already taken. Choose another one.");
        }
        AppUser admin = new AppUser(name, encoder.encode(password), UserRole.ADMIN, now());
        users.save(admin);
        return summary(admin);
    }

    /**
     * Verifies credentials. Wrong username and wrong password produce the
     * same message. Failed attempts are persisted even though this method
     * throws, hence {@code noRollbackFor}.
     */
    @Transactional(noRollbackFor = BankingException.class)
    public AdminAccount login(String username, String password) {
        String name = username == null ? "" : username.trim();
        AppUser user = users.findByUsernameLower(name.toLowerCase(Locale.ROOT)).orElse(null);
        if (user == null || !user.isEnabled()) {
            encoder.matches(password == null ? "" : password, timingDummyHash);
            throw new BankingException("Invalid username or password.");
        }
        LocalDateTime now = now();
        if (user.isLocked(now)) {
            throw new BankingException(lockMessage(user, now));
        }
        if (password == null || !encoder.matches(password, user.getPasswordHash())) {
            user.recordFailedLogin(now, MAX_FAILED_ATTEMPTS, LOCK_MINUTES);
            users.save(user);
            if (user.isLocked(now)) {
                throw new BankingException(lockMessage(user, now));
            }
            throw new BankingException("Invalid username or password.");
        }
        user.recordSuccessfulLogin(now);
        users.save(user);
        return summary(user);
    }

    /** Changes the signed-in admin's password after verifying the current one. */
    @Transactional
    public void changePassword(String username, String currentPassword,
                               String newPassword, String confirmPassword) {
        AppUser user = users.findByUsernameLower(
                        (username == null ? "" : username.trim()).toLowerCase(Locale.ROOT))
                .orElseThrow(() -> new BankingException("Please log in again."));
        if (currentPassword == null || !encoder.matches(currentPassword, user.getPasswordHash())) {
            throw new BankingException("Current password is incorrect.");
        }
        validateNewPassword(user.getUsername(), newPassword, confirmPassword);
        if (encoder.matches(newPassword, user.getPasswordHash())) {
            throw new BankingException("New password must be different from the current password.");
        }
        user.changePasswordHash(encoder.encode(newPassword));
        users.save(user);
    }

    /**
     * Forgot-password reset from the login screen: sets a new password for
     * an existing, enabled admin without asking for the old password or a
     * recovery code. This is a deliberate choice for this single-computer
     * simulation — anyone who can open the app on this computer can reset
     * an admin password, so the login guards against casual access only
     * (see README). The new password must pass the banking-grade policy;
     * only its BCrypt hash is stored, and any failed-attempt lockout is
     * cleared. A disabled admin cannot use this flow — another admin must
     * enable or reset the account from Settings. Returns the account's
     * canonical username so the login form can prefill it.
     */
    @Transactional
    public String forgotPassword(String username, String newPassword, String confirmPassword) {
        String name = username == null ? "" : username.trim();
        AppUser user = users.findByUsernameLower(name.toLowerCase(Locale.ROOT)).orElse(null);
        if (user == null) {
            throw new BankingException(
                    "No admin account with that username. Check the username and try again.");
        }
        if (!user.isEnabled()) {
            throw new BankingException("This admin account is disabled. "
                    + "Ask another admin to enable or reset it in Settings.");
        }
        validateNewPassword(user.getUsername(), newPassword, confirmPassword);
        user.changePasswordHash(encoder.encode(newPassword));
        users.save(user);
        return user.getUsername();
    }

    // ------------------------------------------------------------------
    // Admin management. Every method takes the acting (signed-in) admin's
    // username and re-checks it against the database, so the rules below
    // hold even if a caller bypasses the Settings screen.
    // ------------------------------------------------------------------

    /** Lists all admins for the Settings screen. Signed-in admins only. */
    @Transactional(readOnly = true)
    public List<AdminSummary> listAdmins(String actorUsername) {
        requireAdmin(actorUsername);
        LocalDateTime now = now();
        return users.findAllByOrderByCreatedAtAscUsernameAsc().stream()
                .map(user -> new AdminSummary(user.getUsername(), user.getRole(),
                        user.isEnabled(), user.isLocked(now),
                        user.getCreatedAt(), user.getLastLoginAt()))
                .toList();
    }

    /** Adds another admin. The new password is stored only as a BCrypt hash. */
    @Transactional
    public AdminSummary addAdmin(String actorUsername, String username,
                                 String password, String confirmPassword) {
        requireAdmin(actorUsername);
        String name = validateUsername(username);
        validateNewPassword(name, password, confirmPassword);
        if (users.existsByUsernameLower(name.toLowerCase(Locale.ROOT))) {
            throw new BankingException("That username is already taken. Choose another one.");
        }
        AppUser admin = new AppUser(name, encoder.encode(password), UserRole.ADMIN, now());
        users.save(admin);
        return new AdminSummary(admin.getUsername(), admin.getRole(), true, false,
                admin.getCreatedAt(), null);
    }

    /**
     * Enables or disables an admin. A disabled admin cannot log in (the
     * generic invalid-credentials message). You cannot disable yourself,
     * and the last enabled admin can never be disabled.
     */
    @Transactional
    public void setAdminEnabled(String actorUsername, String targetUsername, boolean enabled) {
        AppUser actor = requireAdmin(actorUsername);
        AppUser target = findTarget(targetUsername);
        if (!enabled) {
            guardLastEnabledAdmin(target, "disabled");
            if (sameUser(actor, target)) {
                throw new BankingException("You cannot disable your own account.");
            }
        }
        target.setEnabled(enabled);
        users.save(target);
    }

    /**
     * Deletes an admin. You cannot delete yourself, and the last enabled
     * admin can never be deleted, so Finora can never be left with no way in.
     */
    @Transactional
    public void deleteAdmin(String actorUsername, String targetUsername) {
        AppUser actor = requireAdmin(actorUsername);
        AppUser target = findTarget(targetUsername);
        guardLastEnabledAdmin(target, "deleted");
        if (sameUser(actor, target)) {
            throw new BankingException("You cannot delete your own account.");
        }
        users.delete(target);
    }

    /**
     * Sets a new password for another admin (forgotten-password help).
     * Stored only as a BCrypt hash; also clears any lockout. Changing your
     * own password goes through {@link #changePassword}, which verifies the
     * current password first.
     */
    @Transactional
    public void resetAdminPassword(String actorUsername, String targetUsername,
                                   String newPassword, String confirmPassword) {
        AppUser actor = requireAdmin(actorUsername);
        AppUser target = findTarget(targetUsername);
        if (sameUser(actor, target)) {
            throw new BankingException(
                    "Use Change Password above to change your own password.");
        }
        validateNewPassword(target.getUsername(), newPassword, confirmPassword);
        target.changePasswordHash(encoder.encode(newPassword));
        users.save(target);
    }

    /** The acting user must exist, be an admin, and be enabled. */
    public AppUser requireAdmin(String actorUsername) {
        String name = actorUsername == null ? "" : actorUsername.trim();
        AppUser actor = users.findByUsernameLower(name.toLowerCase(Locale.ROOT)).orElse(null);
        if (actor == null || actor.getRole() != UserRole.ADMIN || !actor.isEnabled()) {
            throw new BankingException("Please log in as an admin to manage admin users.");
        }
        return actor;
    }

    private AppUser findTarget(String targetUsername) {
        String name = targetUsername == null ? "" : targetUsername.trim();
        return users.findByUsernameLower(name.toLowerCase(Locale.ROOT))
                .orElseThrow(() -> new BankingException("That admin user no longer exists."));
    }

    private boolean sameUser(AppUser a, AppUser b) {
        return a.getUsername().equalsIgnoreCase(b.getUsername());
    }

    private void guardLastEnabledAdmin(AppUser target, String action) {
        if (target.isEnabled() && users.countByRoleAndEnabled(UserRole.ADMIN, true) <= 1) {
            throw new BankingException("The last enabled admin cannot be " + action
                    + ". Add or enable another admin first.");
        }
    }

    private String lockMessage(AppUser user, LocalDateTime now) {
        long minutes = Math.max(1,
                (Duration.between(now, user.getLockedUntil()).toSeconds() + 59) / 60);
        return "Too many failed attempts. This account is locked — try again in "
                + minutes + (minutes == 1 ? " minute." : " minutes.");
    }

    private String validateUsername(String username) {
        String name = username == null ? "" : username.trim();
        if (name.length() < 3 || name.length() > 40 || !name.matches("[A-Za-z0-9._-]+")) {
            throw new BankingException(
                    "Username must be 3-40 characters: letters, digits, dot, underscore or hyphen.");
        }
        return name;
    }

    /** Banking-grade policy (see {@link PasswordPolicy}); set-time only, never at login. */
    private void validateNewPassword(String username, String password, String confirmPassword) {
        String failure = PasswordPolicy.firstFailure(username, password, confirmPassword);
        if (failure != null) {
            throw new BankingException(failure);
        }
    }

    private AdminAccount summary(AppUser user) {
        return new AdminAccount(user.getUsername(), user.getRole(), user.getLastLoginAt());
    }

    private LocalDateTime now() {
        return LocalDateTime.now(clock);
    }
}
