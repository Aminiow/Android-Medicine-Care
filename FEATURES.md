# Features

Everything below is implemented and wired to working UI (no dead buttons, no TODO
placeholders). Each section maps to the original Main5 capability.

## 1. Local multi-user architecture
- **Owner account** created on first run (`OwnerSetupActivity`), full management rights.
- **Multiple profiles** (`users`), each with isolated medicines, schedules, doses,
  inventory, notifications and statistics — every query is scoped by `user_id`.
- **Authentication**: PBKDF2-HMAC-SHA256 hashing, per-profile salt, **lockout** after 5
  failed attempts for 15 minutes. No plaintext passwords, no email/OTP.
- **Profile switching**: quick switch from the More menu (re-authenticate) and sign-out.
- **Owner admin** (`AdminActivity`): add profile, reset a profile's password, remove a
  profile (with confirmation), view the audit log.

## 2. Medication management
- Fields: name, generic/brand name, category (12 forms incl. tablet/capsule/syrup/drops/
  injection/cream/ointment/spray/…), dose amount + unit, administration method,
  description/instructions/notes, and **user-configured safety limits** (max daily amount,
  minimum interval minutes, missed-dose instructions).
- Add / edit / archive / pause, active vs archived lists, search-ready ordering.
- Never hard-deleted while dose history exists (FK `RESTRICT`); archive instead.

## 3. Dose tracking
- States: **upcoming / taken / forgotten / skipped / cancelled**, with **overdue** as a
  derived overlay (never stored).
- Today's doses, upcoming, overdue, full history, per-day agenda.
- Record taken (with automatic inventory consumption), skip (with reason), forget, cancel.
- **Corrections** preserve history: reversing/correcting a dose writes ledger + audit rows
  rather than destroying the original record.
- **Manual extra doses** (PRN / accidental) run the same constraint + consumption logic.
- Duplicate doses prevented by the partial-unique slot index (idempotent scheduling).

## 4. Scheduling engine
- Types: **daily, weekdays, times, frequency, every-N-hours (interval)**.
- Rolling window (default 14 days) generated from **start-of-today in the schedule's local
  timezone**, so a dose due minutes ago is created as overdue for the user to act on.
- Timezone/DST-correct: spring-forward gaps use the earliest valid instant; fall-back
  overlaps fire once.
- Start/end dates, cancel-future and regenerate-upcoming on edits, pause/resume handling.

## 5. Notifications & alerts (native)
- Real Android notifications via `NotificationManager` + **channels** (reminders, critical).
- `AlarmManager.setExactAndAllowWhileIdle` for due reminders; falls back to an inexact
  window when exact alarms are denied.
- Notification **actions**: Taken / Skip (work without opening the app) + Open details.
- **In-app inbox** (`notifications`) with idempotent `dedupe_key`, unread badge, mark-all-read.
- Restoration on **boot / app update / time change / timezone change** (`BootReceiver`).
- Battery-optimisation and exact-alarm guidance surfaced in Settings.

## 6. Calendar
- In-app **month grid** with dose indicators + **agenda** for the selected day (day view).
- Semantic colouring matching dose states.
- Works fully without any system-calendar permission. (Optional system-calendar export is
  documented as a planned enhancement — see Exclusions.)

## 7. Inventory
- Stock per medicine: initial quantity, current quantity, unit, low-stock threshold,
  inventory type (countable/liquid/multiple-packages/usage-based), optimistic `version`.
- **Ledger** of every change (initial, dose_consumed, refill, manual_adjustment,
  correction, reversal) with `balance_after`; invariant `current = initial + Σ changes`.
- Refill, set-exact-count adjustment, transaction history view.
- Unit mismatches are **errors, never silent conversions**. Deleting inventory after any
  consumption is blocked (protects the audit trail).
- Low-stock and out-of-stock surfaced on the dashboard and inventory list.

## 8. Dashboard
- Greeting + active profile, stat cards (due today, taken, low stock), today's dose list
  with inline actions, and upcoming doses.

## 9. Statistics & reports
- Adherence (taken / (taken+skipped+forgotten)) over the last 30 days, a 7-day
  **taken-per-day Canvas bar chart** (no chart library), and summary counts.

## 10. Settings
- Appearance (system/light/dark, applied live), notification permission shortcut,
  **change password**, and **backup / restore**.

## 11. Backup, restore, data protection
- Portable, **versioned JSON** export/import through the Storage Access Framework
  (user-picked location). Restore is a single atomic transaction and warns before replacing
  all data. After restore the user is returned to login.

---

## Intentionally excluded (and why)

These Main5 features exist only to serve a **networked** web app and have no meaningful
offline equivalent; the app replaces their purpose with a local mechanism.

| Main5 feature | Android equivalent / reason omitted |
|---|---|
| Flask-Login server sessions, JWT, API keys, one-time tokens | Local in-memory `Session` + per-profile password |
| Email verification, password-reset links, SMTP | Owner password reset for profiles |
| Telegram / browser-push delivery | Native Android notifications + in-app inbox |
| Server-side APScheduler background jobs | `AlarmManager` + on-launch rolling regeneration |
| SSE / real-time web updates | Not applicable offline |
| Multi-tenant admin user management over HTTP | Owner admin managing local profiles |

## Planned enhancements (not blocking V1)
- Optional **export to the system calendar** (`CalendarContract`, permission-gated,
  de-duplicated). The manifest already declares the calendar permissions.
- Per-medication notification preferences and quiet-hours enforcement in the reminder path.
- Encrypted backups (current backups are plain JSON and contain password hashes — treat the
  file as sensitive).
- Biometric app lock.
