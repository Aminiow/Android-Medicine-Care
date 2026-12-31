package com.aminio.medicare.model;

import com.aminio.medicare.model.Enums.AccountStatus;
import com.aminio.medicare.model.Enums.UserRole;

/** A local profile ("user" in the Main5 sense). */
public class User {
    public long id;
    public String firstName;
    public String lastName;
    public String username;
    public String email;
    public String phone;
    public String passwordHash;
    public UserRole role = UserRole.USER;
    public AccountStatus accountStatus = AccountStatus.ACTIVE;
    public String timezone = "UTC";
    public String language = "en";
    public String dateFormat = "YYYY-MM-DD";
    public String timeFormat = "24h";
    public String theme = "system";
    public String notificationPreferencesJson;
    public int failedLoginCount;
    public Long lockedUntil; // epoch millis UTC
    public Long lastLoginAt; // epoch millis UTC
    public long createdAt;
    public long updatedAt;

    public String displayName() {
        String fn = firstName == null ? "" : firstName.trim();
        String ln = lastName == null ? "" : lastName.trim();
        String full = (fn + " " + ln).trim();
        return full.isEmpty() ? username : full;
    }

    public boolean isActive() { return accountStatus == AccountStatus.ACTIVE; }
}
