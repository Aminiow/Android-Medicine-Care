# Changelog

All notable implementation work on the Medicare Android app.

The format follows [Keep a Changelog](https://keepachangelog.com/en/1.1.0/) and the project
uses [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## v3.0.0 — Original brand identity & logo (2026-12-31)

New, fully original brand identity created from scratch (spec §8). Functionality is unchanged from
V2; this release introduces the *Vitalis* mark and its full logo system and integrates it across the
app. V1 and V2 are preserved untouched.

- **New mark "Vitalis":** a two-tone care capsule whose waist seam is a heartbeat pulse — medicine +
  protection + life/adherence, with no reliance on a medical cross or heart glyph.
- **Original brand palette:** Care Teal `#0E9F8F` / Deep Tide `#0A5750` / Pulse Coral `#FF6B5B` accent
  + cool neutrals; independent light & dark treatments; documented contrast guidance.
- **Complete logo family:** primary lockup (+ dark), standalone symbol (+ dark), app icon (squircle),
  monochrome, small-size — all as editable SVG masters and high-res transparent PNG exports.
- **Android integration:** new adaptive launcher icon (teal-gradient background + white mark foreground
  + themed monochrome layer), full legacy density PNGs (square + circular), new in-app brand vectors on
  splash, login, owner-setup, the About card, and the medicines empty state.
- **Docs:** `branding/BRAND.md` (concept, palette, typography, variations, usage) + SVG/PNG asset tree.

### Verified on device (Xiaomi/Android 16)

- Splash brand mark and the adaptive launcher icon (circular mask) render correctly.
- Owner setup → dashboard → notification-permission flow works end to end.
- Add medicine → add daily schedule → **dose generation no longer crashes** (fix from v2.0.1
  carried forward: generated `schedule_times` ids are written back before dose insert, so the
  foreign-key constraint is satisfied).
- Recording a dose consumes inventory correctly (30 → 29 tablets observed).
- Inventory, Calendar and the More menu screens render with the new identity.
- Instrumentation suite green on device: schedule-engine test 1/1, repository integration 3/3.
- Unit tests: 11 passed / 0 failed.

### Packaging

- `versionCode` 3 / `versionName` 3.0.0.
- Added bilingual `README.md` and `USAGE.md` (English + فارسی), `LICENSE` (GPL-3.0-only),
  `.gitignore`, and `docs/` screenshots/brand images for the repository front page.
- The signing keystore is **not** committed (`keystore/` is git-ignored).

## v2.0.0 — "Aurora Glass" visual re-architecture

Complete UI/UX redesign of V1 per the master design prompts (premium glassmorphism,
floating spatial surfaces, original iconography, fully-designed dual themes, restrained
motion). **Functionality is unchanged** (data, domain, notifications) — only presentation
was elevated. V1 is preserved untouched.

- **Design system** documented in `branding/DESIGN_SYSTEM.md`.
- **Color system** rebuilt as semantic tokens with independent light (porcelain) and dark
  (graphite) themes; aurora gradient window backgrounds + radial accent orbs.
- **Shape language**: asymmetric card radii, sculpted pill buttons, floating glass
  navigation pill, gradient avatar disc, hairline glass strokes.
- **Original iconography**: cohesive outlined vector set (1.8–2.2 stroke, round caps) redrawn
  for navigation, add, check, close and chevrons.
- **Typography**: Display/Title/Body/Caption/Overline scale with tuned tracking.
- **Motion**: restrained activity fade+scale, fragment cross-fade, glass ripples, elevation.
- All screens refactored to the new tokens/styles; both themes verified to build.
- Debug + release APKs rebuilt; 11 unit tests still pass.

## v1.0.0 — Initial native Android conversion

Full offline reimplementation of the `Main5` Flask medication-management app as a native
Java/AndroidX application.

### Analysis & foundation
- **Phase 1:** Complete Main5 source analysis and conversion strategy → `ANALYSIS.md`.
- **Phase 2:** Gradle project scaffold (AGP 8.13.2 / Gradle 8.13 / compileSdk 36 /
  minSdk 26 / JDK 17). Dependencies pinned to versions that resolve in this environment;
  AGP pointed at the SDK `aapt2` via `android.aapt2FromMavenOverride` to work around the
  missing Maven `aapt2` artifact.
- **Phase 3:** Walking skeleton (manifest, Material 3 theme with the Main5 teal/navy
  palette, bottom navigation, splash/login/main shell) — first green `assembleDebug`.

### Data & domain
- **Phase 4:** Hand-written `SQLiteOpenHelper` schema mirroring all 12 Main5 tables with
  foreign keys, indexes, CHECK constraints and partial-unique indexes; model POJOs +
  String-backed enums; repositories for users, medicines, schedules, doses, inventory,
  notifications, audit and settings.
- **Phase 5:** `DoseStateMachine` (transitions + derived overdue), `ScheduleEngine`
  (timezone/DST-correct rolling-window generation, idempotent, cancel/regenerate),
  `InventoryRepository` ledger (consume/reverse/correct/refill/adjust with the balance
  invariant), and `DoseRepository` atomic mark-taken/correct/manual flows with safety
  constraint evaluation.

### App features
- **Phase 6:** Local auth — PBKDF2 hashing, owner bootstrap, profile login, lockout,
  in-memory session.
- **Phase 7:** All screens — dashboard, medicines (CRUD/detail/edit), schedules editor,
  inventory + ledger, in-app calendar (month grid + agenda), history, statistics with a
  dependency-free Canvas bar chart, notifications inbox, settings, owner admin. Added
  backup/restore (versioned JSON via SAF) and quick profile switching.
- **Phase 8:** Native notifications — `AlarmManager` exact alarms with inexact fallback,
  notification channels, dose action buttons, boot/time/timezone re-arming.

### Verification & delivery
- **Phase 9:** Unit tests (11, passing) for the state machine and password hashing;
  on-device integration tests for schema + inventory/dose integrity (compile-ready, require
  hardware). Signed release build. APKs copied to `builds/`.
- **Phase 10:** Documentation — `README.md`, `ARCHITECTURE.md`, `FEATURES.md`,
  `ANDROID_PERMISSIONS.md`, `TESTING.md`, `CHANGELOG.md`.

### Known limitations
- Instrumentation tests not executed here (no connected device/emulator).
- Optional system-calendar export is declared but not yet wired (planned).
- Backups are plain JSON (contain password hashes) — encryption is planned.
- Reminder delivery is best-effort under aggressive OEM battery managers; the app explains
  this and never guarantees exact timing.

---

## خلاصه‌ی تغییرات (فارسی)

### نسخه‌ی ۳.۰.۰ — هویت برند و لوگوی اختصاصی (۱۴۰۵-۱۰-۱۰ / ۲۰۲۶-۱۲-۳۱)

- نشان جدید **Vitalis**: کپسول مراقبتی که خط وسط آن ضربان قلب است؛ بدون استفاده از علامت بعلاوه‌ی
  پزشکی یا نماد قلب.
- پالت برند: سبزآبی مراقبت `#0E9F8F`، آبی‌سبز عمیق `#0A5750`، مرجانی ضربان `#FF6B5B` و رنگ‌های خنثی.
- خانواده‌ی کامل لوگو (نسخه‌ی اصلی، تک‌نماد، آیکون اپ، تک‌رنگ، سایز کوچک) با فایل‌های وکتور قابل‌ویرایش
  و خروجی PNG با پس‌زمینه‌ی شفاف.
- آیکون Adaptive اندروید (پس‌زمینه + لایه‌ی نشان + لایه‌ی تک‌رنگ) و رسترهای چگالی‌های مختلف.
- نمایش نشان در صفحه‌ی شروع، ورود، ساخت مالک، کارت «درباره» و حالت خالی داروها.
- **تأیید روی گوشی واقعی:** صفحه‌ی شروع و آیکون لانچر، ساخت مالک، افزودن دارو، افزودن برنامه و
  **تولید نوبت بدون خطا**، کسر موجودی هنگام ثبت مصرف (۳۰ ← ۲۹)، تقویم و موجودی.
- تست‌ها: ۱۱ تست واحد با موفق، تست‌های یکپارچگی روی دستگاه ۴/۴.
- مستندات دوزبانه (فارسی و انگلیسی) و پروانه‌ی GPL-3.0 افزوده شد؛ کلید امضا در مخزن قرار نگرفته است.

### نسخه‌ی ۲.۰.۰ — بازطراحی کامل رابط «Aurora Glass»

بازطراحی کامل ظاهر (شیشه‌مات، سطوح شناور، آیکون‌های اختصاصی، تم روشن و تیره‌ی کامل، حرکت محدود)
بدون هیچ تغییری در کارکرد. نسخه‌ی ۱ دست‌نخورده باقی ماند.

### نسخه‌ی ۱.۰.۰ — تبدیل به اپ نیتیو اندروید

بازنویسی کامل نسخه‌ی وب Flask به یک اپلیکیشن آفلاین نیتیو: پایگاه داده‌ی SQLite با ۱۲ جدول،
ماشین حالت نوبت، موتور زمان‌بندی با پشتیبانی منطقه‌ی زمانی، دفتر موجودی، احراز هویت PBKDF2،
اعلان‌های نیتیو، تقویم، آمار، پشتیبان‌گیری و مستندات کامل.

### محدودیت‌های شناخته‌شده

- خروجی به تقویم سیستمی اعلام شده اما هنوز پیاده‌سازی نشده است.
- فایل پشتیبان رمزنگاری نمی‌شود (برنامه‌ی نسخه‌های بعد).
- در رابط‌های سخت‌گیر اندروید (مثل MIUI) رسیدن دقیق یادآوری تضمین‌شده نیست.
