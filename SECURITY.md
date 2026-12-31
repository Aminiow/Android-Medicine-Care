# Security

## Threat model

Medicare is a **single-device, single-user-trust** application with **no network access at
all**. That removes most remote attack surface by construction: there is no server to
compromise, no API to abuse, no telemetry to intercept, and the app holds no
`INTERNET` permission.

The realistic risks are **physical/local**: someone with your unlocked phone, someone with
the database file, or someone who obtains your backup.

## What is protected

| Asset | Protection |
|---|---|
| Passwords | PBKDF2-HMAC-SHA256 with a per-profile random salt; only the hash and salt are stored. Plain passwords are never written to disk or logs. |
| Brute force | Per-profile failed-attempt counter with a lockout window. |
| Profile isolation | Every query is scoped by `user_id`; there is no code path that reads another profile's rows. |
| Auditability | Administrative and correction actions append rows to an audit log that the UI exposes. |
| Data integrity | Foreign keys are enforced; the inventory ledger preserves an invariant so a dose cannot be double-consumed. |

## What is **not** protected (be honest about this)

- **The database is not encrypted at rest.** It is a standard app-private SQLite file. Any
  person with root access, a custom recovery, or an ADB backup on a debuggable build can read
  it. Profile passwords gate the *UI*, not the *file*.
- **Backups are plain JSON.** An exported backup contains all of that profile's health data
  plus the password hash and salt. Treat the file as sensitive medical data.
- **No device binding.** A restored backup can be imported anywhere.
- **Notifications are visible on the lock screen** by default, and they contain medicine names.
  Set your Android lock-screen notification preference to hide content if that matters to you.
- **There is no remote wipe and no recovery service.** If you lose the owner password and
  remember no other profile's password, the data is only recoverable from a backup you made.

## Recommendations for users

1. Protect the device itself (biometric or strong PIN) — that is the real encryption boundary.
2. Store exports somewhere private and, if you want confidentiality, encrypt them yourself
   (e.g. put them in an encrypted container) before syncing to any cloud.
3. Do not use a password you reuse elsewhere; the file is not encrypted, so a weak password
   buys you little.
4. Keep a regular backup — the app has no cloud copy to restore from.

## Reporting a vulnerability

Please **do not open a public issue** for a security problem. Email the maintainer privately
(GitHub profile: [`Aminiow`](https://github.com/Aminiow)) describing the issue and how to
reproduce it. You will get an acknowledgement and a fix timeline; the goal is to patch before
disclosure.

## Planned improvements

- Optional SQLCipher-style at-rest encryption behind a user toggle.
- Encrypted, passphrase-derived backup format.
- Per-profile hide-notification-content setting.
