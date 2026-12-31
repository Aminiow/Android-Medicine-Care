package com.aminio.medicare.domain;

import android.content.ContentValues;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import com.aminio.medicare.data.CursorUtils;
import com.aminio.medicare.data.Database;
import com.aminio.medicare.model.Enums.DoseStatus;
import com.aminio.medicare.model.Enums.ScheduleType;
import com.aminio.medicare.model.Medicine;
import com.aminio.medicare.model.Schedule;
import com.aminio.medicare.model.ScheduleTime;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;

/**
 * Generates the rolling window of upcoming dose events for schedules. Idempotent
 * via the partial-unique index on (schedule_id, scheduled_at) — INSERT OR IGNORE.
 *
 * Mirrors Main5 schedules/engine.py. Doses are generated from the *start of today*
 * in the schedule's local timezone, so a dose that was due minutes ago today is
 * created as UPCOMING (overdue) for the user to act on. Past doses and non-UPCOMING
 * doses are never touched.
 */
public final class ScheduleEngine {

    public static final int DEFAULT_DAYS_AHEAD = 14;

    private final Database db;

    public ScheduleEngine(Database db) { this.db = db; }

    public int generateForSchedule(Schedule s, Medicine med, int daysAhead, long nowMs) {
        if (!s.isActive) return 0;
        if (med == null || !med.canGenerateDoses()) return 0;

        ZoneId tz = zone(s.timezone);
        LocalDate todayLocal = Instant.ofEpochMilli(nowMs).atZone(tz).toLocalDate();

        LocalDate windowStart = s.startDate.isAfter(todayLocal) ? s.startDate : todayLocal;
        LocalDate windowEnd = todayLocal.plusDays(daysAhead + 1L); // exclusive
        if (s.endDate != null && s.endDate.isBefore(windowEnd)) {
            windowEnd = s.endDate.plusDays(1); // inclusive end date
        }
        if (!windowEnd.isAfter(windowStart)) return 0;

        SQLiteDatabase w = db.writable();
        w.beginTransaction();
        int created;
        try {
            if (s.scheduleType == ScheduleType.INTERVAL) {
                created = generateInterval(w, s, tz, windowStart, windowEnd);
            } else {
                created = generateDayBased(w, s, med, tz, windowStart, windowEnd);
            }
            w.setTransactionSuccessful();
        } finally {
            w.endTransaction();
        }
        return created;
    }

    public int generateForSchedule(Schedule s, Medicine med) {
        return generateForSchedule(s, med, DEFAULT_DAYS_AHEAD, System.currentTimeMillis());
    }

    private int generateDayBased(SQLiteDatabase w, Schedule s, Medicine med,
                                 ZoneId tz, LocalDate start, LocalDate end) {
        if (s.times.isEmpty()) return 0;
        int created = 0;
        for (LocalDate day = start; day.isBefore(end); day = day.plusDays(1)) {
            if (!dayMatches(s, day)) continue;
            for (ScheduleTime st : s.times) {
                long scheduledUtc = combineUtc(day, st.scheduledTime, tz);
                if (tryCreateDose(w, s, st.id, scheduledUtc)) created++;
            }
        }
        return created;
    }

    private int generateInterval(SQLiteDatabase w, Schedule s, ZoneId tz,
                                 LocalDate windowStart, LocalDate windowEnd) {
        if (s.intervalHours == null || s.intervalHours <= 0) return 0;
        long intervalMs = s.intervalHours * 3_600_000L;
        long anchorUtc = combineUtc(s.startDate, LocalTime.MIDNIGHT, tz);
        long windowStartUtc = combineUtc(windowStart, LocalTime.MIDNIGHT, tz);
        long windowEndUtc = combineUtc(windowEnd, LocalTime.MIDNIGHT, tz);

        long current;
        if (anchorUtc >= windowStartUtc) {
            current = anchorUtc;
        } else {
            long elapsed = windowStartUtc - anchorUtc;
            long steps = elapsed / intervalMs;
            current = anchorUtc + steps * intervalMs;
            while (current < windowStartUtc) current += intervalMs;
        }

        int created = 0;
        int iterations = 0;
        while (current < windowEndUtc && iterations < 5000) {
            if (tryCreateDose(w, s, null, current)) created++;
            current += intervalMs;
            iterations++;
        }
        return created;
    }

    public int cancelFutureDoses(long scheduleId, long nowMs) {
        ContentValues cv = new ContentValues();
        cv.put("status", DoseStatus.CANCELLED.code);
        cv.put("updated_at", nowMs);
        return db.writable().update("dose_events", cv,
                "schedule_id=? AND status='upcoming' AND scheduled_at>?",
                new String[]{String.valueOf(scheduleId), String.valueOf(nowMs)});
    }

    public int regenerateUpcoming(Schedule s, Medicine med, int daysAhead, long nowMs) {
        db.writable().delete("dose_events",
                "schedule_id=? AND status='upcoming' AND scheduled_at>?",
                new String[]{String.valueOf(s.id), String.valueOf(nowMs)});
        return generateForSchedule(s, med, daysAhead, nowMs);
    }

    public int generateAllActive(List<Schedule> schedules, java.util.function.Function<Long, Medicine> medLookup) {
        int total = 0;
        for (Schedule s : schedules) {
            try {
                total += generateForSchedule(s, medLookup.apply(s.medicineId),
                        DEFAULT_DAYS_AHEAD, System.currentTimeMillis());
            } catch (Exception e) {
                // never let one bad schedule abort the whole run
            }
        }
        return total;
    }

    // ---------------------------------------------------------------- internals

    private boolean tryCreateDose(SQLiteDatabase w, Schedule s, Long scheduleTimeId, long scheduledUtc) {
        try (Cursor c = w.query("dose_events", new String[]{"id"},
                "schedule_id=? AND scheduled_at=?",
                new String[]{String.valueOf(s.id), String.valueOf(scheduledUtc)}, null, null, null)) {
            if (c.moveToFirst()) return false;
        }
        ContentValues cv = new ContentValues();
        cv.put("medicine_id", s.medicineId);
        cv.put("schedule_id", s.id);
        if (scheduleTimeId == null) cv.putNull("schedule_time_id"); else cv.put("schedule_time_id", scheduleTimeId);
        cv.put("user_id", s.userId);
        cv.put("scheduled_at", scheduledUtc);
        cv.put("status", DoseStatus.UPCOMING.code);
        cv.put("is_manual", 0);
        long now = System.currentTimeMillis();
        cv.put("created_at", now);
        cv.put("updated_at", now);
        long id = w.insertWithOnConflict("dose_events", null, cv, SQLiteDatabase.CONFLICT_IGNORE);
        return id != -1;
    }

    private boolean dayMatches(Schedule s, LocalDate d) {
        if (s.scheduleType == ScheduleType.WEEKDAYS) {
            // java DayOfWeek: MONDAY=1..SUNDAY=7 → python 0..6
            int pyWeekday = d.getDayOfWeek().getValue() - 1;
            return s.weekdays.contains(pyWeekday);
        }
        return true; // DAILY, TIMES, FREQUENCY
    }

    /**
     * Combine a local date+time in the schedule timezone to UTC epoch millis.
     * Spring-forward gaps resolve to the earliest valid instant; fall-back overlaps
     * use the first occurrence (Java's ZonedDateTime default).
     */
    private long combineUtc(LocalDate d, LocalTime t, ZoneId tz) {
        LocalDateTime ldt = LocalDateTime.of(d, t);
        return ldt.atZone(tz).toInstant().toEpochMilli();
    }

    private static ZoneId zone(String tz) {
        try { return ZoneId.of(tz == null ? "UTC" : tz); }
        catch (Exception e) { return ZoneOffset.UTC; }
    }
}
