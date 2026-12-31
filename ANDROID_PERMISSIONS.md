# Android Permissions & Runtime Requirements

Medicare requests only the permissions it actually uses. It needs **no internet**
permission at all — the app performs no network requests.

| Permission | Why it is needed | When requested |
|---|---|---|
| `POST_NOTIFICATIONS` | Show dose reminder notifications (Android 13+). | On entering the main screen; Settings has a shortcut. |
| `VIBRATE` | Haptic feedback on reminder notifications. | Implicit (channel/vibration). |
| `RECEIVE_BOOT_COMPLETED` | Re-arm dose alarms after the device reboots. | Declared in manifest (`BootReceiver`). |
| `WAKE_LOCK` | Keep the alarm trigger reliable through Doze. | Declared in manifest. |
| `SCHEDULE_EXACT_ALARM` / `USE_EXACT_ALARM` | Fire reminders at the precise dose time. | Declared; falls back to inexact windows if denied. |
| `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS` | Improve reminder reliability under aggressive battery management. | Offered in Settings guidance. |
| `READ_CALENDAR` / `WRITE_CALENDAR` | Optional system-calendar export (planned). | Only if/when the export feature is used. |

## Exact alarms (Android 12+)

`SCHEDULE_EXACT_ALARM` may be denied. `Reminders` catches `SecurityException` and falls back
to `AlarmManager.setWindow(...)` (a 15-minute window), so reminders still arrive, just less
precisely. The app never promises guaranteed on-the-second delivery.

## Notification permission

If `POST_NOTIFICATIONS` is not granted, notifications are skipped silently, but the **in-app
inbox still records every alert**, so no information is lost. Settings shows an
"Enable notifications" shortcut.

## Battery optimisation & Doze

Manufacturer battery managers can delay or drop alarms even when granted. The app:
- uses `setExactAndAllowWhileIdle` (survives Doze better than `setExact`),
- re-arms on boot / package replace / time / timezone change,
- regenerates the rolling dose window on every app launch,
- and explains the caveat in Settings. Delivery remains best-effort by design.

## No data leaves the device

- No analytics, no tracking, no crash reporting, no remote APIs.
- Passwords are stored only as PBKDF2 hashes; plaintext is never persisted or logged.
- Backups are explicit, user-initiated files (see `FEATURES.md` for the encryption caveat).
