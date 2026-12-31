package com.aminio.medicare.auth;

import com.aminio.medicare.Services;
import com.aminio.medicare.data.UserRepository;
import com.aminio.medicare.model.Enums.AccountStatus;
import com.aminio.medicare.model.Enums.UserRole;
import com.aminio.medicare.model.User;

import java.util.List;

/**
 * Local authentication + owner bootstrap for the offline app. Replaces Main5's
 * server-session / email-verification / OTP flows with an on-device password check
 * and a first-run owner setup.
 */
public class AuthService {

    private final Services services;

    public AuthService(Services services) { this.services = services; }

    public boolean needsSetup() { return !services.users().hasAnyUser(); }

    public List<User> profiles() { return services.users().listAll(); }

    /** Create the very first profile, which becomes the owner. */
    public User bootstrapOwner(String firstName, String lastName, String username, String password) {
        if (services.users().hasOwner()) {
            throw new IllegalStateException("An owner already exists");
        }
        User owner = createProfile(firstName, lastName, username, password, UserRole.OWNER);
        services.session().signIn(owner);
        return owner;
    }

    public User createProfile(String firstName, String lastName, String username,
                              String password, UserRole role) {
        if (username == null || username.trim().isEmpty())
            throw new IllegalArgumentException("Username is required");
        if (services.users().usernameExists(username.trim()))
            throw new IllegalArgumentException("Username already taken");
        if (password == null || password.length() < 4)
            throw new IllegalArgumentException("Password must be at least 4 characters");

        User u = new User();
        u.firstName = firstName == null ? "" : firstName.trim();
        u.lastName = lastName == null ? "" : lastName.trim();
        u.username = username.trim();
        u.role = role == null ? UserRole.USER : role;
        u.accountStatus = AccountStatus.ACTIVE;
        u.timezone = java.time.ZoneId.systemDefault().getId();
        u.passwordHash = PasswordUtil.hash(password);
        long id = services.users().insert(u);
        return services.users().findById(id);
    }

    /** Unlock a profile; throws on failure with a user-facing message. */
    public User unlock(long userId, String password) {
        UserRepository.AuthResult r = services.users().authenticate(userId, password);
        if (r.locked) {
            long mins = Math.max(1, r.lockRemainingMs / 60000);
            throw new LockedException("Too many attempts. Try again in " + mins + " min.");
        }
        if (!r.success) throw new BadCredentialsException("Incorrect password");
        User u = services.users().findById(userId);
        if (u == null || !u.isActive()) throw new BadCredentialsException("Profile unavailable");
        services.session().signIn(u);
        return u;
    }

    public void signOut() { services.session().signOut(); }

    public static class LockedException extends RuntimeException {
        public LockedException(String m) { super(m); }
    }
    public static class BadCredentialsException extends RuntimeException {
        public BadCredentialsException(String m) { super(m); }
    }
}
