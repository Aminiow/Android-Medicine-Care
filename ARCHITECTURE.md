# Architecture

Medicare is organised as a small, layered Java app with no third-party runtime
dependencies beyond AndroidX, Material and Gson. Persistence is hand-written SQLite
(`SQLiteOpenHelper`) chosen over Room because Room/Work artifacts are not available in
this environment's offline Maven cache, while raw SQLite is pure framework and lets the
schema mirror Main5 exactly (CHECK constraints, partial-unique indexes, foreign keys).

## Package layout (`com.aminio.medicare`)

```
MedicareApp.java        Application: builds singletons (Database, Services)
Services.java           Lazy service locator: repositories + engine + Session

model/                  Plain data objects + Enums (String-backed, mirror Main5)
  User, Medicine, Schedule, ScheduleTime, DoseEvent,
  Inventory, InventoryTransaction, AppNotification, AuditLog, Enums

data/
  MedicareDbHelper      SQLiteOpenHelper: full schema, indexes, CHECKs, FKs
  Database              Process-wide DB accessor (readable/writable)
  CursorUtils           Null-safe cursor mapping + format helpers
  UserRepository        Profile CRUD + local auth (lockout)
  MedicineRepository    Medicine CRUD + archive/pause
  ScheduleRepository    Schedule + days + times + revisions
  DoseRepository        Dose queries + atomic mark/correct/manual + constraints
  InventoryRepository   Ledger: consume/reverse/correct/refill/adjust + queries
  NotificationRepository In-app inbox (idempotent via dedupe_key)
  AuditRepository       Append-only audit trail
  SystemSettingsRepository Key/value app settings
  BackupService         Versioned JSON export/restore

domain/
  DoseStateMachine      Pure transition rules (allowed actions, overdue, guards)
  ScheduleEngine        Rolling-window dose generation, cancel/regenerate
  ConstraintViolation   Safety-limit result (BLOCK/WARNING)
  AppException          Validation/NotFound/Conflict/UnitMismatch/InsufficientStock

auth/
  PasswordUtil          PBKDF2WithHmacSHA256 + per-profile salt
  AuthService           Owner bootstrap, unlock, profile creation
  Session               Currently-unlocked profile (in-memory)

notif/
  Reminders             AlarmManager exact-alarm scheduling (rolling window)
  NotificationHelper    Channels + dose notifications with actions
  DoseReceiver          Alarm fires → post notification + record inbox entry
  DoseActionReceiver    Notification actions (Taken / Skip)
  BootReceiver          Re-arm after boot / update / time / timezone change

ui/
  SplashActivity, LoginActivity, OwnerSetupActivity, MainActivity (bottom nav)
  DashboardFragment, MedicinesFragment, CalendarFragment, InventoryFragment, MoreFragment
  MedicineEditActivity, MedicineDetailActivity, ScheduleEditActivity,
  InventoryDetailActivity, DoseDetailActivity, HistoryActivity, StatisticsActivity,
  NotificationsActivity, SettingsActivity, AdminActivity
  widget/ DoseAdapter, DoseActions, BarChartView
```

## Database schema

Twelve tables mirror the Main5 models one-to-one. Storage conventions:

- **Timestamps** (`created_at`, `scheduled_at`, …) are INTEGER epoch-millis **UTC**.
- **Calendar dates** (`start_date` / `end_date`) are TEXT ISO-8601 (`yyyy-MM-dd`) in the
  owning schedule's local timezone.
- **Times-of-day** (`scheduled_time`) are TEXT `HH:mm`.
- **Decimal quantities** are TEXT (parsed with `BigDecimal`) so the inventory ledger stays
  exact — never float/REAL.

Tables: `users`, `medicines`, `schedules`, `schedule_days`, `schedule_times`,
`schedule_revisions`, `dose_events`, `inventory`, `inventory_transactions`,
`notifications`, `audit_logs`, `system_settings`.

## Integrity rules (enforced in the DB, then again in code)

| Rule | Mechanism |
|---|---|
| Idempotent scheduling — one generated dose per slot | partial unique index `uq_dose_schedule_slot (schedule_id, scheduled_at) WHERE schedule_id IS NOT NULL` |
| A dose consumes stock at most once | partial unique index `uq_inv_tx_dose_consumed (dose_event_id) WHERE transaction_type='dose_consumed' AND dose_event_id IS NOT NULL` |
| At most one "acted" timestamp per dose; status↔timestamp agreement | CHECK constraints on `dose_events` |
| Non-negative quantities / balances | CHECK constraints on `dose_events`, `inventory`, `inventory_transactions` |
| Interval schedule requires hours | CHECK `schedule_type != 'interval' OR interval_hours > 0` |
| Inventory never goes negative | CHECK `current_quantity >= 0`, `balance_after >= 0` |
| Foreign keys cascade/restrict per Main5 | FK clauses + `setForeignKeyConstraintsEnabled(true)` |

## Business logic flow (mark-taken example)

`DoseRepository.markTaken` runs inside one SQLite transaction:
1. Lock/load the dose (ownership-scoped).
2. Validate the transition via `DoseStateMachine`.
3. Resolve quantity + unit (explicit → schedule-time → medicine default).
4. Evaluate safety constraints (`checkConstraints`); blocking violations raise `Conflict`
   unless the user deliberately overrides (logged).
5. Consume inventory (`InventoryRepository.consumeForDose`) — writes a ledger row and
   bumps the cached balance + version.
6. Update the dose status/timestamps.
7. Append an audit entry (before/after snapshot, forced flag, delay).
8. Commit. Corrections instead produce REVERSAL / CORRECTION ledger rows; the original dose
   is never deleted.

## Threading

SQLite access is on the main thread for these small, local operations; writes are wrapped
in explicit transactions. There is no network, so no async I/O layer is required.
