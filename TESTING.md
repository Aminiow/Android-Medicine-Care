# Testing

## Build verification (performed in this environment)

| Command | Result |
|---|---|
| `./gradlew assembleDebug` | **BUILD SUCCESSFUL** → `app/build/outputs/apk/debug/app-debug.apk` (~6.3 MB) |
| `./gradlew assembleRelease` | **BUILD SUCCESSFUL** → signed `app-release.apk` (~4.5 MB) |
| `./gradlew testDebugUnitTest` | **BUILD SUCCESSFUL** — 11 tests, 0 failures, 0 errors |

Artifacts copied to [`builds/`](builds/): `Medicare-debug.apk`, `Medicare-release.apk`.

## Unit tests (pure JVM — `app/src/test/`)

These run without a device and cover the highest-risk pure logic.

- **`DoseStateMachineTest`** (6 tests)
  - UPCOMING allows taken/forgotten/skipped/cancel, not correct.
  - TAKEN / FORGOTTEN / SKIPPED allow only correct.
  - CANCELLED is terminal (no actions).
  - "Overdue" is derived only for UPCOMING (past = true, future/acted = false).
  - Correcting an UPCOMING or CANCELLED dose is rejected.
- **`PasswordUtilTest`** (5 tests)
  - PBKDF2 hash/verify round trip.
  - Wrong password rejected.
  - Same password → different hashes (random salt); both verify.
  - Tampered digest rejected (constant-time compare).
  - Null stored hash never verifies.

Result: **11 passed / 0 failed**.

## Instrumentation tests (on-device — `app/src/androidTest/`)

**`RepositoryIntegrationTest`** exercises the real SQLite schema and the integrity rules:

- `medicineCrudRoundTrips` — insert/read a medicine with exact `BigDecimal` dose.
- `markTakenConsumesInventoryOnce` — taking a dose decrements the ledger balance by the
  quantity and sets `actual_taken_at`.
- `dailyLimitBlocksWhenExceeded` — a dose over the configured daily max raises a blocking
  `Conflict`, while `force=true` records it anyway.

> **Status: not executed here.** These require a connected device or emulator
> (`./gradlew connectedDebugAndroidTest`), which is not available in this build
> environment. They compile as part of the project and are ready to run on hardware.

## Manual test checklist (recommended on device)

1. First launch → owner setup → dashboard renders empty.
2. Add a medicine with inventory (initial stock) → appears in Medicines + Inventory.
3. Add a daily schedule with 2–3 times → doses appear on Today/Calendar for the next 14 days.
4. Mark a dose Taken → inventory decreases; a ledger row appears in Inventory detail.
5. Correct a Taken dose to Skipped → inventory is restored via a REVERSAL row.
6. Add a second profile → data is isolated; switching shows only that profile's records.
7. Trigger a reminder (short-dated dose) → notification with Taken/Skip actions; actions work.
8. Reboot device → reminders re-arm (verify a future dose still notifies).
9. Settings → change password → must re-login with the new password.
10. Settings → export backup → JSON file; on a fresh install, restore → data returns intact.

## Offline verification

The app declares no `INTERNET` permission and makes no network calls. All functionality
(owner setup, medicine/dose/inventory/schedule, notifications, statistics, backup/restore)
operates with airplane mode enabled.
