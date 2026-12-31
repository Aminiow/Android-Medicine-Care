package com.aminio.medicare.auth;

import com.aminio.medicare.model.User;

/** Holds the currently-unlocked profile for the running app session. */
public final class Session {
    private User currentUser;

    public User current() { return currentUser; }
    public Long currentUserId() { return currentUser == null ? null : currentUser.id; }
    public boolean isSignedIn() { return currentUser != null; }

    public void signIn(User u) { this.currentUser = u; }
    public void signOut() { this.currentUser = null; }
}
