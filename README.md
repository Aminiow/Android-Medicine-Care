<div align="center">

<img src="docs/brand/hero.png" alt="Medicare — Vitalis brand lockup" width="100%" />

# Medicare — Android Medicine Care

**A fully offline, native Android app for managing medicines, doses, schedules and inventory — for you and your whole family.**

100% on-device · no server · no internet · no cloud · no tracking

[English](#english) · [فارسی](#فارسی)

</div>

---

<a name="english"></a>

## English

### What it is

Medicare is a **native Android** (Java + XML, Material 3) medication-management application.
All data lives in a local **SQLite** database on the device — there is no backend, no WebView,
and no network permission at all. It is designed as a serious personal/family health tool:
a real dose state machine, a timezone-correct recurring scheduling engine, and an inventory
ledger in which every stock change is an auditable transaction.

### Highlights

- **Multi-profile, fully isolated** — one owner plus independent family profiles; every query is scoped by user, so one person's medicines never leak into another's view.
- **Password-protected profiles** — PBKDF2-HMAC-SHA256 with per-profile salt and lockout after repeated failures; quick profile switching.
- **A real dose state machine** — `upcoming / taken / forgotten / skipped / cancelled`, with "overdue" as a derived overlay. Corrections preserve history via ledger reversals + an audit trail.
- **Recurring scheduling engine** — daily, weekdays, explicit times, frequency, every-N-hours; timezone/DST-correct rolling window; idempotent dose generation.
- **Inventory ledger** — every change is a transaction; the invariant `current = initial + Σ changes` is enforced, double consumption is impossible, and no silent unit conversion happens.
- **Native reminders** — `AlarmManager` exact alarms (with inexact fallback), notification channels, **Taken / Skip action buttons** directly on the notification, re-arming after reboot or time/timezone change, plus an in-app notification inbox.
- **Calendar, statistics & history** — month grid with agenda, adherence rate with a custom Canvas bar chart (no chart library), full dose history.
- **Backup & restore** — versioned JSON export/import through the Storage Access Framework.
- **Original brand identity** — the *Vitalis* mark (a care capsule whose seam is a heartbeat pulse) with a complete logo family, adaptive launcher icon and a documented design system.
- **Light & dark themes**, both fully designed — not an inverted palette.

### Screenshots

| Splash | Dashboard |
|---|---|
| <img src="docs/screenshots/splash.png" width="200" alt="Splash with brand mark"> | <img src="docs/screenshots/dashboard.png" width="200" alt="Dashboard"> |

| Medicines | Medicine detail |
|---|---|
| <img src="docs/screenshots/medicines.png" width="200" alt="Medicine list"> | <img src="docs/screenshots/medicine-detail.png" width="200" alt="Medicine detail"> |

| Inventory | Calendar |
|---|---|
| <img src="docs/screenshots/inventory.png" width="200" alt="Inventory ledger"> | <img src="docs/screenshots/calendar.png" width="200" alt="Calendar"> |

The app icon on a real launcher (adaptive icon, circular mask):

<img src="docs/screenshots/launcher-icon.png" width="200" alt="Launcher icon on device" />

### Install

Grab the APK from the [latest release](../../releases):

- **`Medicare-release.apk`** — signed release build (recommended)
- **`Medicare-debug.apk`** — debug build for testing

```
Requirements: Android 8.0+ (API 26), any phone or tablet.
```

> On Xiaomi/Redmi (HyperOS/MIUI) enable **Settings → Developer options → Install via USB**
> if a sideload is refused with `INSTALL_FAILED_USER_RESTRICTED`.
> Aggressive OEM battery managers may delay exact alarms — whitelist the app if reminders are late.

### Build from source

```bash
git clone https://github.com/Aminiow/Android-Medicine-Care.git
cd Android-Medicine-Care
# point local.properties at your SDK, or set ANDROID_HOME
./gradlew assembleDebug            # -> app/build/outputs/apk/debug/
./gradlew testDebugUnitTest        # unit tests (pure logic)
```

| Toolchain | Version |
|---|---|
| Android Gradle Plugin | 8.13.2 |
| Gradle | 8.13 |
| JDK | 17 |
| compileSdk / targetSdk / minSdk | 36 / 34 / 26 |

Release signing is configured against `keystore/medicare-release.keystore`, which is
**not** committed. Create your own with `keytool -genkeypair ...` or remove the
`signingConfigs` block for an unsigned build.

### Project layout

```
app/src/main/java/com/aminio/medicare/
  model/     plain data objects + enums (User, Medicine, Schedule, DoseEvent, Inventory, …)
  data/      SQLiteOpenHelper, repositories, backup service
  domain/    dose state machine, schedule engine, constraints, exceptions
  auth/      PBKDF2 hashing, session, auth service
  notif/     channels, alarm scheduling, receivers
  ui/        activities, fragments, adapters, custom views
branding/    SVG masters, PNG exports, BRAND.md, DESIGN_SYSTEM.md
docs/        screenshots and brand images used by this README
```

Built APKs are published as **release assets**, not committed to git history.

### Documentation

| File | Contents |
|---|---|
| [USAGE.md](USAGE.md) | Step-by-step how-to, English + Persian |
| [FEATURES.md](FEATURES.md) | Full feature reference |
| [ARCHITECTURE.md](ARCHITECTURE.md) | Layering, data model, design decisions |
| [ANALYSIS.md](ANALYSIS.md) | Source-analysis and conversion notes |
| [ANDROID_PERMISSIONS.md](ANDROID_PERMISSIONS.md) | Every permission and why it is needed |
| [TESTING.md](TESTING.md) | Unit + instrumentation test guide |
| [CHANGELOG.md](CHANGELOG.md) | Release history |
| [CONTRIBUTING.md](CONTRIBUTING.md) | Dev setup, conventions, how to send a PR |
| [SECURITY.md](SECURITY.md) | Threat model and what is / isn't protected |
| [branding/BRAND.md](branding/BRAND.md) | Brand concept, palette, typography |
| [branding/DESIGN_SYSTEM.md](branding/DESIGN_SYSTEM.md) | Visual system: color, shape, type, motion |

### What was intentionally left out

This is an **offline** app by design, so server-side concepts from typical medication
platforms are deliberately absent and replaced locally:

| Not present | Local replacement |
|---|---|
| Server sessions, JWT, API keys | In-process `Session` |
| Email verification / password-reset links | Owner password reset |
| Telegram / browser push | Native notifications + in-app inbox |
| A scheduler service | `AlarmManager` + regeneration on launch |
| Multi-tenant web admin | Local owner administration |
| Cloud sync | JSON backup / restore |

### Medical disclaimer

Medicare is an organizational aid. **It is not a medical device and gives no medical
advice.** Never change a dose, schedule or therapy based on this app — follow your
physician's and pharmacist's instructions. Inventory math can be wrong if you enter
wrong data; always check the actual medication you are holding.

### Contributing

Issues and pull requests are welcome. Please open an issue before a large change so the
design can be discussed first, and run `./gradlew testDebugUnitTest` before submitting.

### License

Distributed under the **GNU General Public License v3.0 only** — see [LICENSE](LICENSE).

```
Android-Medicine-Care — offline medication management for Android
Copyright (C) 2026 Aminiow

This program is free software: you can redistribute it and/or modify
it under the terms of the GNU General Public License as published by
the Free Software Foundation, version 3 of the License.

This program is distributed in the hope that it will be useful,
but WITHOUT ANY WARRANTY; without even the implied warranty of
MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
GNU General Public License for more details.
```

---

<a name="فارسی"></a>

## فارسی

### Medicare چه هست

**Medicare** یک اپلیکیشن **کاملاً آفلاین و نیتیو** برای اندروید (جاوا + XML، Material 3) برای
مدیریت داروها، نوبت‌های مصرف، برنامه‌های زمان‌بندی و موجودی است. تمام داده‌ها در یک پایگاه
داده‌ی **SQLite** روی خود گوشی ذخیره می‌شوند؛ **هیچ سروری وجود ندارد، هیچ اتصال اینترنتی
برقرار نمی‌شود و هیچ داده‌ای ارسال یا ردگیری نمی‌شود.** حریم خصوصی شما به‌صورت پیش‌فرض
محافظت‌شده است، چون اصلاً داده‌ای از دستگاه خارج نمی‌شود.

### ویژگی‌های کلیدی

- **چند پروفایل با جداسازی کامل** — یک مالک به‌همراه پروفایل‌های مستقل برای اعضای خانواده؛ هر پرس‌وجو بر اساس شناسه‌ی کاربر محدود می‌شود، پس داروهای یک نفر هرگز در نمای نفر دیگری دیده نمی‌شود.
- **پروفایل رمزدار** — هش رمز عبور با PBKDF2-HMAC-SHA256 و نمک اختصاصی برای هر پروفایل، همراه با قفل شدن پس از تلاش‌های ناموفق مکرر؛ تعویض سریع پروفایل.
- **ماشین حالت واقعی نوبت مصرف** — وضعیت‌های `upcoming / taken / forgotten / skipped / cancelled` و حالت «عقب‌افتاده» به‌عنوان لایه‌ی محاسبه‌شده. اصلاحات، تاریخچه را با ثبت برگشت‌های دفتر موجودی و ردیف ممیزی حفظ می‌کنند.
- **موتور زمان‌بندی دوره‌ای** — روزانه، روزهای مشخص هفته، ساعت‌های دلخواه، تعداد دفعات، و هر N ساعت؛ محاسبه با در نظر گرفتن منطقه‌ی زمانی و تغییر ساعت تابستانی؛ تولید نوبت‌ها خودتکرارناپذیر (idempotent) است.
- **دفتر موجودی** — هر تغییر موجودی یک تراکنش ثبت‌شده است؛ رابطه‌ی `موجودی فعلی = اولیه + مجموع تغییرات` همیشه برقرار است، مصرف دوباره‌ی یک نوبت غیرممکن است، و تبدیل واحد به‌صورت پنهان انجام نمی‌شود.
- **یادآوری‌های نیتیو** — آلارم دقیق با `AlarmManager` (با گزینه‌ی جایگزین غیردقیق)، کانال‌های اعلان، دکمه‌های **مصرف شد / رد کردن** روی خودِ اعلان، راه‌اندازی دوباره پس از ریستارت یا تغییر ساعت و منطقه‌ی زمانی، و صندوق پیام‌های داخل اپ.
- **تقویم، آمار و تاریخچه** — نمای ماه با فهرست روز، نرخ پایبندی به‌درمان با نمودار میله‌ای رسم‌شده با Canvas (بدون کتابخانه‌ی نمودار)، و تاریخچه‌ی کامل نوبت‌ها.
- **پشتیبان‌گیری و بازیابی** — خروجی/ورودی JSON نسخه‌دار از طریق انتخابگر فضای ذخیره‌سازی سیستم (SAF).
- **هویت بصری اختصاصی** — نشان *Vitalis*: کپسول مراقبتی که خط وسط آن ضربان قلب است، با خانواده‌ی کامل لوگو، آیکون Adaptive برای لانچر و سامانه‌ی طراحی مستندشده.
- **تم روشن و تیره، هر دو کامل طراحی‌شده** — نه صرفاً وارونه‌سازی رنگ‌ها.

### راهنمای نصب

فایل APK را از [آخرین نسخه](../../releases) دریافت کنید:

- **`Medicare-release.apk`** — نسخه‌ی امضاشده و پیشنهادی
- **`Medicare-debug.apk`** — نسخه‌ی آزمایشی

**نیازمندی:** اندروید ۸.۰ یا بالاتر (API 26)، گوشی یا تبلت.

> در گوشی‌های شیائومی/ردمی (هایپر‌اواس یا MIUI) اگر نصب با پیام `INSTALL_FAILED_USER_RESTRICTED`
> رد شد، گزینه‌ی **تنظیمات ← گزینه‌های توسعه‌دهنده ← نصب از طریق USB** را فعال کنید.
> مدیران باتری سخت‌گیرانه ممکن است یادآوری‌ها را با تأخیر نمایش دهند؛ در این حالت برنامه را
> در فهرست مجاز (whitelist) باتری قرار دهید.

### ساخت از کد منبع

```bash
git clone https://github.com/Aminiow/Android-Medicine-Care.git
cd Android-Medicine-Care
./gradlew assembleDebug            # -> app/build/outputs/apk/debug/
./gradlew testDebugUnitTest        # تست‌های واحد
```

| ابزار | نسخه |
|---|---|
| Android Gradle Plugin | 8.13.2 |
| Gradle | 8.13 |
| JDK | 17 |
| compileSdk / targetSdk / minSdk | 36 / 34 / 26 |

کلید امضای نسخه‌ی نهایی در پوشه‌ی `keystore/` قرار دارد و **روی گیت‌هاب منتشر نشده است**.
برای ساخت شخصی، خودتان با `keytool -genkeypair` یک کلید بسازید یا بخش `signingConfigs` را
حذف کنید تا نسخه‌ی بدون امضا تولید شود.

### مستندات

| فایل | محتوا |
|---|---|
| [USAGE.md](USAGE.md) | آموزش گام‌به‌گام استفاده (فارسی و انگلیسی) |
| [FEATURES.md](FEATURES.md) | مرجع کامل امکانات |
| [ARCHITECTURE.md](ARCHITECTURE.md) | معماری، مدل داده و تصمیم‌های فنی |
| [ANDROID_PERMISSIONS.md](ANDROID_PERMISSIONS.md) | مجوزها و دلیل هر کدام |
| [TESTING.md](TESTING.md) | راهنمای تست‌ها |
| [CHANGELOG.md](CHANGELOG.md) | تاریخچه‌ی نسخه‌ها |
| [branding/BRAND.md](branding/BRAND.md) | مفهوم برند، رنگ‌ها و تایپوگرافی |

### چه چیزهایی عمداً حذف شده‌اند

این برنامه از طراحی **آفلاین** است، بنابراین مفهوم‌های سمت سرور که در پلتفرم‌های دارویی
معمول دیده می‌شود آگاهانه حذف و با معادل محلی جایگزین شده‌اند:

| مورد حذف‌شده | جایگزین محلی |
|---|---|
| نشست سروری، JWT، کلید API | `Session` درون برنامه |
| تأیید ایمیل و لینک بازنشانی رمز | بازنشانی رمز توسط مالک |
| تلگرام و پوش مرورگر | اعلان نیتیو + صندوق پیام داخل اپ |
| سرویس زمان‌بندی سمت سرور | `AlarmManager` + تولید دوباره هنگام اجرا |
| مدیریت چندمشتری وب | مدیریت محلی توسط مالک |
| همگام‌سازی ابری | پشتیبان‌گیری/بازیابی JSON |

### سلب مسئولیت پزشکی

Medicare یک ابزار **کمکی برای نظم و پیگیری** است. این برنامه **تجهیز پزشکی نیست و هیچ توصیه‌ی
پزشکی ارائه نمی‌کند.** هرگز بر پایه‌ی اطلاعات این برنامه دوز، برنامه یا درمان خود را تغییر
ندهید؛ همیشه دستور پزشک و داروساز خود را ملاک قرار دهید. اگر داده‌ی نادرست وارد کنید، محاسبات
موجودی نیز نادرست خواهد بود — پیش از مصرف، خودِ دارو را بررسی کنید.

### مشارکت

گزارش خطا و درخواست تغییر (Pull Request) خوش‌آمد است. لطفاً پیش از یک تغییر بزرگ یک Issue باز
کنید تا درباره‌ی طراحی گفت‌وگو کنیم، و پیش از ثبت تغییرات `./gradlew testDebugUnitTest` را اجرا کنید.

### پروانه

این پروژه تحت **پروانه‌ی عمومی گنو نسخه ۳ (GPL-3.0-only)** منتشر شده است؛ متن کامل را در فایل
[LICENSE](LICENSE) بخوانید.

---

<div align="center">

**Made as a fully offline, privacy-first Android application.**

</div>
