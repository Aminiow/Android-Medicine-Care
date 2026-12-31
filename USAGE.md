# How to Use Medicare / راهنمای استفاده

**English** · [فارسی](#راهنمای-استفاده-فارسی)

---

## English

### 1. First launch — create the owner

On the very first start you are asked to create an **owner** account. The owner is the
administrator of the device install: they can add, edit and remove family profiles and can
reset a profile's password.

1. Enter a first and last name (used only for display).
2. Choose a **username** — this is what you tap on the profile list.
3. Set a **password**. It is never stored in plain text; only a PBKDF2-HMAC-SHA256 hash with a
   per-profile salt is kept.
4. Tap **Create profile**.

The app then asks permission to send notifications — allow it if you want dose reminders.

### 2. Add a medicine

**Medicines → + (floating button)**

| Field | Meaning |
|---|---|
| Name | What you call it, e.g. *Aspirin* |
| Dosage form | Tablet, capsule, syrup, injection, drops, … (12 forms) |
| Dose amount | How much per dose, e.g. `1` |
| Unit | Unit for the amount, e.g. `tablet`, `ml` — **never converted silently** |
| Max per day | Safety limit; the app blocks a dose that would exceed it |
| Min interval | Minimum minutes between two doses |
| Initial stock | How much you have right now (creates the first ledger entry) |
| Low-stock alert | Warn when stock falls to or below this number |
| Notes / missed-dose instruction | Free text, shown on the medicine screen |

Open a medicine to see its inventory, schedules and actions (**Edit**, **Archive**,
**Adjust / refill**, **Record extra dose**).

### 3. Add a schedule (this generates doses)

**Medicine → Schedules → Add schedule**

- **Type** — Daily · Weekdays · Specific times · Frequency · Every N hours
- **Start / End date** — end is optional
- **Dose times** — add one or more clock times (for time-based types)

Saving a schedule immediately generates the dose window for the next days. Editing or
removing a schedule cancels the doses it produced and regenerates them, so you never end up
with orphan reminders.

### 4. Take, skip or correct a dose

From the **Overview** tab (or directly from a reminder notification):

- **Taken** — records the dose and consumes inventory in the same transaction.
- **Skip** — marks the dose skipped; **no** inventory is consumed.
- **Notification actions** — *Taken* / *Skip* buttons appear on the reminder itself.

**Corrections.** If you took a dose at the wrong time or the wrong amount, correct it rather
than deleting it: the app writes a reversing ledger entry plus the new one, and records an
audit row. History is never silently rewritten.

**Extra dose.** Took something outside the plan? *Record extra dose* adds it manually. If it
would break your daily maximum or minimum interval, the app warns you and lets you confirm
deliberately.

### 5. Understand the statuses

| Status | Meaning |
|---|---|
| Upcoming | Scheduled, not due yet |
| Due | Inside its taking window |
| Overdue | Past its window and not handled (derived, not stored) |
| Taken | Recorded as consumed — inventory decreased |
| Skipped | Deliberately not taken — inventory untouched |
| Forgotten | Window passed without action |
| Cancelled | Removed by a schedule edit |

### 6. Inventory

**Inventory tab** → choose a medicine → **Adjust / refill**

Every entry shows the current balance and the full transaction list. The invariant is always
true:

```
current stock = initial stock + Σ all transactions
```

So a refill, a correction, a manual dose and a skipped dose are all explainable and traceable.
Low-stock items are flagged on the Overview and Inventory screens.

### 7. Calendar, statistics, history

- **Calendar** — month grid; tap a day to see its agenda and act on doses.
- **Statistics** (More → Statistics) — adherence rate, per-medicine breakdown, and a bar chart
  of the last days.
- **History** (More → History) — chronological record of everything taken, skipped or missed.
- **Notifications** (More → Notifications) — the in-app copy of every reminder, even if the
  system notification was dismissed.

### 8. Family profiles

**More → Switch profile** to move between profiles instantly. The owner can add or remove
profiles and reset a password under **More → Administration**; every administrative action is
written to the audit log on the same screen.

### 9. Backup and restore

**More → Settings → Data**

- **Export backup** writes a single versioned JSON file through the system file picker. It
  contains all of the current profile's data.
- **Import backup** reads such a file back.

Keep backups private: the file contains your health data (and password hashes).
Backups are not encrypted in this version.

### 10. Theme and reminders

**More → Settings**

- Theme: system / light / dark.
- Reminder lead time and quiet hours per profile where applicable.
- Security: change your password.

> **Xiaomi / Redmi / other aggressive OEMs:** if reminders arrive late, allow the app
> *Autostart*, disable *Battery saver* optimisation for it, and keep *Exact alarms* granted.

---

<a name="راهنمای-استفاده-فارسی"></a>

## راهنمای استفاده (فارسی)

### ۱. اولین اجرا — ساخت حساب مالک

در نخستین اجرای برنامه از شما خواسته می‌شود یک حساب **مالک** بسازید. مالک مدیر این نصب است:
می‌تواند پروفایل‌های اعضای خانواده را بیفزاید، ویرایش یا حذف کند و رمز آن‌ها را بازنشانی نماید.

1. نام و نام خانوادگی را وارد کنید (فقط برای نمایش استفاده می‌شود).
2. یک **نام کاربری** انتخاب کنید — همان چیزی که در فهرست پروفایل‌ها لمس می‌کنید.
3. یک **رمز عبور** تعیین کنید. رمز هرگز به‌صورت متن ذخیره نمی‌شود؛ تنها هش PBKDF2-HMAC-SHA256
   به‌همراه نمک اختصاصی همان پروفایل نگه داشته می‌شود.
4. روی **Create profile** بزنید.

سپس برنامه اجازه‌ی ارسال اعلان را می‌پرسد؛ اگر یادآور مصرف می‌خواهید، آن را مجاز کنید.

### ۲. افزودن دارو

**Medicines ← دکمه‌ی شناور +**

| فیلد | معنا |
|---|---|
| Name | نام دارو، مثلاً *آسپرین* |
| Dosage form | شکل دارو: قرص، کپسول، شربت، آمپول، قطره و… (۱۲ شکل) |
| Dose amount | مقدار هر نوبت، مثلاً `1` |
| Unit | واحد مقدار، مثلاً `tablet` یا `ml` — **هرگز به‌صورت پنهان تبدیل واحد نمی‌شود** |
| Max per day | سقف ایمنی روزانه؛ اگر نوبتی از آن عبور کند، برنامه جلویش را می‌گیرد |
| Min interval | کمترین فاصله‌ی زمانی (دقیقه) بین دو نوبت |
| Initial stock | مقدار موجودی فعلی که اولین رکورد دفتر موجودی را می‌سازد |
| Low-stock alert | هشدار وقتی موجودی به این عدد یا کمتر برسد |
| Notes / missed-dose instruction | یادداشت آزاد و دستورالعمل فراموشی دوز، نمایش داده‌شده در صفحه‌ی دارو |

با باز کردن یک دارو، موجودی، برنامه‌ها و عملیات **ویرایش**، **بایگانی**، **Adjust / refill** و
**Record extra dose** را می‌بینید.

### ۳. افزودن برنامه‌ی زمان‌بندی (نوبت‌ها از همین‌جا ساخته می‌شوند)

**دارو ← Schedules ← Add schedule**

- **نوع** — روزانه · روزهای هفته · ساعت‌های مشخص · تعداد دفعات · هر N ساعت
- **تاریخ شروع / پایان** — پایان اختیاری است
- **ساعت‌های مصرف** — یک یا چند ساعت اضافه کنید (برای انواع مبتنی بر ساعت)

با ذخیره‌ی برنامه، پنجره‌ی نوبت‌های روزهای آینده بلافاصله تولید می‌شود. ویرایش یا حذف یک
برنامه، نوبت‌های ساخته‌شده‌ی آن را لغو و دوباره تولید می‌کند؛ بنابراین هیچ یادآور یتیمی باقی
نمی‌ماند.

### ۴. مصرف، رد یا اصلاح یک نوبت

از تب **Overview** یا مستقیماً از خودِ اعلان یادآور:

- **Taken (مصرف شد)** — نوبت ثبت می‌شود و در همان تراکنش از موجودی کسر می‌گردد.
- **Skip (رد کردن)** — نوبت رد شده علامت می‌خورد و **هیچ** موجودی‌ای کم نمی‌شود.
- **دکمه‌های روی اعلان** — گزینه‌های *Taken* و *Skip* روی خود یادآور هم هست.

**اصلاح.** اگر نوبت را در ساعت یا مقدار اشتباه ثبت کردید، به‌جای حذف، آن را اصلاح کنید: برنامه
یک تراکنش برگشت و سپس تراکنش درست را می‌نویسد و یک ردیف ممیزی ثبت می‌کند. تاریخچه هرگز بی‌صدا
بازنویسی نمی‌شود.

**دوز اضافه.** خارج از برنامه دارو مصرف کردید؟ با *Record extra dose* دستی ثبتش کنید. اگر از سقف
روزانه یا کمترین فاصله‌ی زمانی عبور کند، برنامه هشدار می‌دهد و می‌توانید آگاهانه تأیید کنید.

### ۵. معنی وضعیت‌ها

| وضعیت | معنا |
|---|---|
| Upcoming | برنامه‌ریزی‌شده، هنوز نرسیده |
| Due | داخل پنجره‌ی مجاز مصرف |
| Overdue | از پنجره گذشته و تعیین تکلیف نشده (محاسبه‌شده، نه ذخیره‌شده) |
| Taken | مصرف‌شده — موجودی کم شده |
| Skipped | عمداً رد شده — موجودی دست‌نخورده |
| Forgotten | پنجره بدون اقدام گذشت |
| Cancelled | با ویرایش برنامه لغو شده |

### ۶. موجودی

تب **Inventory** ← انتخاب دارو ← **Adjust / refill**

هر رکورد، موجودی فعلی و فهرست کامل تراکنش‌ها را نشان می‌دهد. این رابطه همیشه برقرار است:

```
موجودی فعلی = موجودی اولیه + مجموع همه‌ی تراکنش‌ها
```

پس هر شارژ، اصلاح، دوز اضافه و دوز ردشده قابل توضیح و ردیابی است. اقلام کم‌موجود در صفحات
Overview و Inventory علامت می‌خورند.

### ۷. تقویم، آمار و تاریخچه

- **Calendar** — نمای ماه؛ روی روز بزنید تا برنامه‌ی آن روز را ببینید و اقدام کنید.
- **Statistics** (از منوی More) — نرخ پایبندی به‌درمان، تفکیک هر دارو، و نمودار میله‌ی روزهای اخیر.
- **History** — ثبت زمانی همه‌ی مصرف‌ها، رد کردن‌ها و فراموشی‌ها.
- **Notifications** — نسخه‌ی درون‌برنامه‌ای هر یادآور، حتی اگر اعلان سیستم را بسته باشید.

### ۸. پروفایل‌های خانواده

با **More ← Switch profile** سریع بین پروفایل‌ها جابه‌جا شوید. مالک می‌تواند از
**More ← Administration** پروفایل بیفزاید یا حذف کند و رمز را بازنشانی نماید؛ هر اقدام
مدیریتی در همین صفحه در گزارش ممیزی ثبت می‌شود.

### ۹. پشتیبان‌گیری و بازیابی

**More ← Settings ← Data**

- **Export backup** همه‌ی داده‌های پروفایل فعلی را در یک فایل JSON نسخه‌دار (از طریق انتخابگر
  فایل سیستم) می‌نویسد.
- **Import backup** چنین فایلی را بازمی‌گرداند.

این فایل را محرمانه نگه دارید: شامل اطلاعات سلامت شما (و هش رمزها) است. در این نسخه پشتیبان
رمزنگاری نشده است.

### ۱۰. تم و یادآوری‌ها

**More ← Settings**

- تم: سیستمی / روشن / تیره
- زمان پیش‌از‌موعده‌ی یادآور و ساعات سکوت (بر اساس پیکربندی پروفایل)
- امنیت: تغییر رمز عبور

> **شیائومی/ردمی و سایر رابط‌های سخت‌گیر:** اگر یادآوری‌ها با تأخیر می‌رسند، گزینه‌ی
> *Autostart* را برای برنامه مجاز کنید، بهینه‌سازی باتری را برایش غیرفعال کنید، و اجازه‌ی
> *Exact alarms* را بازبینی نمایید.

### نکته‌ی پایانی

Medicare یک ابزار نظم‌دهی است، نه دستگاه پزشکی و نه منبع توصیه‌ی پزشکی. تصمیم‌های درمانی را
فقط با پزشک و داروساز خود بگیرید.
