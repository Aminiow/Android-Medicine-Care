package com.aminio.medicare.data;

import android.content.ContentValues;
import android.database.Cursor;

import com.aminio.medicare.auth.PasswordUtil;
import com.aminio.medicare.model.Enums.AccountStatus;
import com.aminio.medicare.model.Enums.UserRole;
import com.aminio.medicare.model.User;

import java.util.ArrayList;
import java.util.List;

/**
 * Profile persistence + local authentication (lockout after repeated failures).
 * Replaces Main5's server-session/OTP flows with an on-device password check.
 */
public class UserRepository {

    private static final int MAX_FAILED = 5;
    private static final long LOCK_MS = 15 * 60 * 1000L; // 15 minutes

    private final Database db;

    public UserRepository(Database db) { this.db = db; }

    public long insert(User u) {
        long now = System.currentTimeMillis();
        ContentValues cv = toValues(u);
        cv.put("created_at", now);
        cv.put("updated_at", now);
        return db.writable().insert("users", null, cv);
    }

    public void update(User u) {
        ContentValues cv = toValues(u);
        cv.put("updated_at", System.currentTimeMillis());
        db.writable().update("users", cv, "id=?", new String[]{String.valueOf(u.id)});
    }

    public void setPassword(long userId, String rawPassword) {
        ContentValues cv = new ContentValues();
        cv.put("password_hash", PasswordUtil.hash(rawPassword));
        cv.put("failed_login_count", 0);
        cv.put("locked_until", (Long) null);
        cv.put("updated_at", System.currentTimeMillis());
        db.writable().update("users", cv, "id=?", new String[]{String.valueOf(userId)});
    }

    public User findById(long id) {
        try (Cursor c = db.readable().query("users", null, "id=?",
                new String[]{String.valueOf(id)}, null, null, null)) {
            return c.moveToFirst() ? map(c) : null;
        }
    }

    public User findByUsername(String username) {
        try (Cursor c = db.readable().query("users", null, "username=?",
                new String[]{username}, null, null, null)) {
            return c.moveToFirst() ? map(c) : null;
        }
    }

    public boolean usernameExists(String username) {
        return count("username=?", new String[]{username}) > 0;
    }

    public List<User> listAll() {
        List<User> out = new ArrayList<>();
        try (Cursor c = db.readable().query("users", null, null, null, null, null,
                "last_name COLLATE NOCASE ASC, first_name COLLATE NOCASE ASC")) {
            while (c.moveToNext()) out.add(map(c));
        }
        return out;
    }

    public boolean hasAnyUser() { return count(null, null) > 0; }

    public boolean hasOwner() {
        return count("role=?", new String[]{UserRole.OWNER.code}) > 0;
    }

    public int count(String where, String[] args) {
        try (Cursor c = db.readable().rawQuery(
                "SELECT COUNT(*) FROM users" + (where == null ? "" : " WHERE " + where), args)) {
            return c.moveToFirst() ? c.getInt(0) : 0;
        }
    }

    public void delete(long userId) {
        db.writable().delete("users", "id=?", new String[]{String.valueOf(userId)});
    }

    // ---- auth ----

    /** Result of an unlock attempt. */
    public static final class AuthResult {
        public final boolean success;
        public final boolean locked;
        public final long lockRemainingMs;
        public AuthResult(boolean success, boolean locked, long lockRemainingMs) {
            this.success = success; this.locked = locked; this.lockRemainingMs = lockRemainingMs;
        }
    }

    public AuthResult authenticate(long userId, String rawPassword) {
        User u = findById(userId);
        if (u == null) return new AuthResult(false, false, 0);
        long now = System.currentTimeMillis();
        if (u.lockedUntil != null && u.lockedUntil > now) {
            return new AuthResult(false, true, u.lockedUntil - now);
        }
        if (PasswordUtil.verify(rawPassword, u.passwordHash)) {
            ContentValues cv = new ContentValues();
            cv.put("failed_login_count", 0);
            cv.put("locked_until", (Long) null);
            cv.put("last_login_at", now);
            cv.put("updated_at", now);
            db.writable().update("users", cv, "id=?", new String[]{String.valueOf(userId)});
            return new AuthResult(true, false, 0);
        }
        int fails = u.failedLoginCount + 1;
        ContentValues cv = new ContentValues();
        cv.put("failed_login_count", fails);
        if (fails >= MAX_FAILED) {
            cv.put("locked_until", now + LOCK_MS);
            cv.put("failed_login_count", 0);
            db.writable().update("users", cv, "id=?", new String[]{String.valueOf(userId)});
            return new AuthResult(false, true, LOCK_MS);
        }
        cv.put("updated_at", now);
        db.writable().update("users", cv, "id=?", new String[]{String.valueOf(userId)});
        return new AuthResult(false, false, 0);
    }

    private ContentValues toValues(User u) {
        ContentValues cv = new ContentValues();
        cv.put("first_name", u.firstName);
        cv.put("last_name", u.lastName);
        cv.put("username", u.username);
        cv.put("email", u.email);
        cv.put("phone", u.phone);
        cv.put("password_hash", u.passwordHash);
        cv.put("role", u.role.code);
        cv.put("account_status", u.accountStatus.code);
        cv.put("timezone", u.timezone);
        cv.put("language", u.language);
        cv.put("date_format", u.dateFormat);
        cv.put("time_format", u.timeFormat);
        cv.put("theme", u.theme);
        cv.put("notification_preferences_json", u.notificationPreferencesJson);
        cv.put("failed_login_count", u.failedLoginCount);
        if (u.lockedUntil == null) cv.putNull("locked_until"); else cv.put("locked_until", u.lockedUntil);
        if (u.lastLoginAt == null) cv.putNull("last_login_at"); else cv.put("last_login_at", u.lastLoginAt);
        return cv;
    }

    private User map(Cursor c) {
        User u = new User();
        u.id = c.getLong(c.getColumnIndexOrThrow("id"));
        u.firstName = CursorUtils.getString(c, "first_name");
        u.lastName = CursorUtils.getString(c, "last_name");
        u.username = CursorUtils.getString(c, "username");
        u.email = CursorUtils.getString(c, "email");
        u.phone = CursorUtils.getString(c, "phone");
        u.passwordHash = CursorUtils.getString(c, "password_hash");
        u.role = UserRole.fromCode(CursorUtils.getString(c, "role"));
        u.accountStatus = AccountStatus.fromCode(CursorUtils.getString(c, "account_status"));
        u.timezone = CursorUtils.getString(c, "timezone");
        u.language = CursorUtils.getString(c, "language");
        u.dateFormat = CursorUtils.getString(c, "date_format");
        u.timeFormat = CursorUtils.getString(c, "time_format");
        u.theme = CursorUtils.getString(c, "theme");
        u.notificationPreferencesJson = CursorUtils.getString(c, "notification_preferences_json");
        u.failedLoginCount = c.getInt(c.getColumnIndexOrThrow("failed_login_count"));
        u.lockedUntil = CursorUtils.getLong(c, "locked_until");
        u.lastLoginAt = CursorUtils.getLong(c, "last_login_at");
        u.createdAt = c.getLong(c.getColumnIndexOrThrow("created_at"));
        u.updatedAt = c.getLong(c.getColumnIndexOrThrow("updated_at"));
        return u;
    }
}
