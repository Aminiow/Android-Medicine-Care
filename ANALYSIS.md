# Phase 1 — Main5 Source Analysis & Android Conversion Strategy

This document records the analysis of the reference Flask project
`Sources/Main5` and the strategy used to rebuild it as a **native, offline Android
application** (`Medicare`, package `com.aminio.medicare`).

---

## 1. Existing architecture (Main5)

- **Stack:** Python 3.11, Flask, Flask-SQLAlchemy, Flask-Login, Flask-WTF, APScheduler,
  SQLite (Postgres optional). Front-end is server-rendered Jinja templates + vanilla JS
  (no SPA framework), delivered as a PWA with SSE for live notifications.
- **Layout:** a Flask app factory (`app/__init__.py:create_app`) that registers feature
  blueprints. Each feature is a package with a consistent split:
  `routes.py` (HTML), `api.py` (JSON `/api/v1`), `services.py` (business logic),
  `forms.py` (validation). Models live in `app/models/`.
- **Feature packages:** `auth`, `dashboard`, `medicines`, `schedules`, `doses`,
  `inventory`, `notifications`, `settings`, `owner`, `admin`, `api`.
- **Design rules (README + code comments):**
  1. Dose history is **never deleted**; corrections create audit records.
  2. Inventory is a **ledger** — `current_quantity` is a cache, `InventoryTransaction`
     is the source of truth; double-clicks cannot consume stock twice.
  3. Schedule changes are **versioned** (`ScheduleRevision`) and never rewrite past doses.
  4. Admins manage accounts only; they cannot read private medication records.

## 2. Database models (→ Android Room-free SQLite schema)

| Main5 model | Table | Notes for Android port |
|---|---|---|
| `User` (role user/admin/owner, status active/suspended/disabled) | `users` | Becomes **Main User (owner)** + **local profiles**. Password → PBKDF2 hash. Email/verification dropped (no server). |
| `UserSession`, `OneTimeToken`, `ApiKey` | `user_sessions`, `one_time_tokens`, `api_keys` | Server-session mechanics. **Replaced** by in-app session state + local profile lock. Not needed offline. |
| `Medicine` (+ `MedicineCategory`) | `medicines` | Full port incl. safety fields (`max_daily_amount`, `min_interval_minutes`, `missed_dose_instructions`). |
| `Schedule` (+ `ScheduleType`, `ScheduleDay`, `ScheduleTime`, `ScheduleRevision`) | `schedules`, `schedule_days`, `schedule_times`, `schedule_revisions` | Full port incl. versioning. |
| `DoseEvent` (+ `DoseStatus`) | `dose_events` | Full port incl. partial-unique idempotency index + CHECK constraints. |
| `Inventory`, `InventoryTransaction` (+ enums) | `inventory`, `inventory_transactions` | Full ledger port incl. partial-unique double-consumption guard. |
| `Notification` (+ `NotificationType`) | `notifications` | In-app notification inbox; **plus** real Android notifications. |
| `AuditLog` | `audit_logs` | Append-only audit trail (dose corrections, profile changes). |
| `SystemSetting` | `system_settings` | App-wide owner settings (backup format version, etc.). |

### Integrity rules preserved verbatim
- `dose_events`: partial unique index on `(schedule_id, scheduled_at)` where
  `schedule_id IS NOT NULL` → scheduler idempotency (no duplicate doses).
- `dose_events`: CHECK — at most one action timestamp; TAKEN⇒`actual_taken_at`,
  FORGOTTEN⇒`marked_forgotten_at`, SKIPPED⇒`marked_skipped_at`; quantity ≥ 0.
- `inventory_transactions`: partial unique index on `dose_event_id` where
  `transaction_type='dose_consumed'` → a dose consumes stock at most once.
- `inventory_transactions`: CHECK `balance_after >= 0`.
- `schedules`: CHECK interval type requires `interval_hours > 0`.

## 3. Business logic mapped to Android

- **Dose state machine** (`doses/state_machine.py`) → `DoseStateMachine.java`.
  States UPCOMING/TAKEN/FORGOTTEN/SKIPPED/CANCELLED; actions TAKEN/FORGOTTEN/SKIPPED
  from UPCOMING, CORRECT from acted states, CANCELLED terminal. `is_overdue` is a
  derived overlay, never stored.
- **Dose services** (`doses/services.py`) → `DoseRepository`. Atomic mark_taken
  (lock → state check → resolve qty/unit → constraint check → consume inventory →
  update → audit → commit). Corrections produce reversal/correction ledger rows +
  audit; original dose never deleted. Manual extra doses supported. Constraint checks
  (daily max, min interval) are **warnings/blocks phrased carefully** — the app never
  claims a dose is "safe".
- **Scheduling engine** (`schedules/engine.py`) → `ScheduleEngine`. Rolling window
  (default 14 days) from start-of-today in the schedule's local timezone; day-based
  (daily/weekdays/times/frequency) and interval types; DST gap/overlap documented
  behaviour; idempotent insert; `cancel_future_doses` / `regenerate_upcoming_doses`.
- **Inventory engine** (`inventory/services.py`) → `InventoryRepository`. Ledger
  invariant `current = initial + Σ changes`; unit mismatch is an error (no silent
  conversion); consume/reverse/correct/refill/adjust; delete blocked once consumed.
- **Auth** (`auth/services.py`) → `AuthRepository` + `PasswordUtil`. Lockout after
  5 failures for 15 min. Email/OTP flows removed (no network). `change_password`,
  owner reset of profile passwords retained.
- **Owner** (`owner/services.py`) → `OwnerRepository`. Profile create/edit/remove,
  role/status, password reset, audit log listing, app settings.
- **Dashboard** (`dashboard/services.py`) → `DashboardRepository`. Overview counts,
  next dose, today timeline, adherence (daily/weekly/monthly), timeseries for charts.
- **Notification jobs** (`notifications/jobs.py`) → `ReminderEngine` + `DoseReceiver`.
  Upcoming (lead time), due, overdue (interval + max count), low stock, running out.
  Idempotent via `dedupe_key`. Quiet hours respected for non-critical alerts.
- **Preferences** (`notifications/preferences.py`) → `NotificationPrefs` stored as JSON
  on the profile; merged with defaults on read.

## 4. UI reference

- **Palette (tokens.css):** primary teal `#0d9488` (hover `#0f766e`), navy neutral scale
  `#f8fafc`→`#0f172a`, semantic success `#16a34a`, warning `#d97706`, danger `#dc2626`,
  info `#2563eb`. Radii 6–16px. Light + dark themes.
- **Navigation (sidebar.html):** Overview (Dashboard, Today, History, Statistics),
  Medication (Medicines, Schedules, Inventory), Account (Notifications, Settings),
  Administration (Admin, Owner). Avatar + role in the footer, sign-out.
- **Android translation:** Material 3, bottom navigation
  (Dashboard · Medicines · Calendar · Inventory · More), a persistent profile switcher,
  cards for doses/medicines, date pickers, and the same semantic colour coding for
  dose states (taken=success, overdue=danger, skipped=warning, upcoming=info).

## 5. Android conversion strategy (technology choices)

- **Language/UI:** Java + XML layouts + AndroidX + Material Components.
- **Persistence:** hand-written `SQLiteOpenHelper` (`MedicareDbHelper`) — chosen over
  Room because Room/Work artifacts are **not available** in this machine's offline Maven
  cache, while raw SQLite is pure framework and needs no downloads. Foreign keys,
  indexes, CHECK constraints and transactions mirror the Main5 schema exactly.
- **Scheduling:** `AlarmManager` (`setExactAndAllowWhileIdle`) for dose reminders +
  `BroadcastReceiver`s for boot / time / timezone change, plus an on-launch rolling
  regeneration. No permanently-running foreground service (per spec §18).
- **Notifications:** `NotificationManager` + notification channels + action buttons
  (Taken / Skip / Snooze / Open) handled by `DoseActionReceiver`.
- **Calendar:** in-app calendar (month/week/day/agenda) built from local dose data;
  optional export to the system calendar via `CalendarContract` (permission-gated,
  de-duplicated). The app works fully without calendar permission.
- **Charts:** custom `View` (Canvas) bar/line charts — no third-party chart dependency.
- **Passwords:** PBKDF2WithHmacSHA256 (javax.crypto) with per-user salt.
- **minSdk 26 / target 34 / compile 36:** minSdk 26 gives native `java.time`
  (timezone/DST correctness) and notification channels without core-library
  desugaring (which would require an uncached artifact).
- **Dependencies:** only libraries already present in the local Gradle cache
  (appcompat, material, recyclerview, constraintlayout, viewpager2, cardview, fragment,
  lifecycle, gson). No network fetch is required for a normal build.

## 6. Known limitations / intentional exclusions

- **Server-session/JWT/API-keys/SMTP/Telegram/SSE** — these exist only to serve a
  networked web app. The offline app replaces them with local profile/session state and
  real Android notifications. They are intentionally excluded (documented in FEATURES.md).
- **Email verification / password-reset links** — meaningless without email; replaced by
  owner password reset for profiles.
- **Exact-alarm & notification delivery** — Android may deny exact alarms (API 31+) or
  kill background work under aggressive battery optimisation. The app requests the right
  permissions, explains impact, and falls back to inexact windows; delivery is best-effort
  and never falsely guaranteed (spec §8.1/§18).
