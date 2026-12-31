package com.aminio.medicare.data;

import android.content.ContentValues;
import android.database.Cursor;

import com.aminio.medicare.model.Enums.ScheduleType;
import com.aminio.medicare.model.Schedule;
import com.aminio.medicare.model.ScheduleTime;

import java.util.ArrayList;
import java.util.List;

/** Schedule persistence including its days, times and immutable revisions. */
public class ScheduleRepository {

    private final Database db;

    public ScheduleRepository(Database db) { this.db = db; }

    public long insert(Schedule s) {
        long now = System.currentTimeMillis();
        android.database.sqlite.SQLiteDatabase w = db.writable();
        w.beginTransaction();
        try {
            ContentValues cv = toValues(s);
            cv.put("created_at", now);
            cv.put("updated_at", now);
            long id = w.insert("schedules", null, cv);
            s.id = id;
            writeChildren(w, s);
            w.setTransactionSuccessful();
            return id;
        } finally {
            w.endTransaction();
        }
    }

    /** Replace a schedule's configuration; records a revision with before/after JSON. */
    public void update(Schedule s, String previousJson, String newJson,
                       Long changedByUserId, String reason) {
        long now = System.currentTimeMillis();
        android.database.sqlite.SQLiteDatabase w = db.writable();
        w.beginTransaction();
        try {
            ContentValues cv = toValues(s);
            cv.put("updated_at", now);
            w.update("schedules", cv, "id=?", new String[]{String.valueOf(s.id)});
            w.delete("schedule_days", "schedule_id=?", new String[]{String.valueOf(s.id)});
            w.delete("schedule_times", "schedule_id=?", new String[]{String.valueOf(s.id)});
            writeChildren(w, s);
            if (previousJson != null || newJson != null) {
                ContentValues r = new ContentValues();
                r.put("schedule_id", s.id);
                r.put("changed_by_user_id", changedByUserId);
                r.put("previous_configuration", previousJson == null ? "" : previousJson);
                r.put("new_configuration", newJson == null ? "" : newJson);
                r.put("reason", reason);
                r.put("changed_at", now);
                w.insert("schedule_revisions", null, r);
            }
            w.setTransactionSuccessful();
        } finally {
            w.endTransaction();
        }
    }

    public void setActive(long id, boolean active) {
        ContentValues cv = new ContentValues();
        cv.put("is_active", active ? 1 : 0);
        cv.put("updated_at", System.currentTimeMillis());
        db.writable().update("schedules", cv, "id=?", new String[]{String.valueOf(id)});
    }

    public Schedule findById(long id) {
        try (Cursor c = db.readable().query("schedules", null, "id=?",
                new String[]{String.valueOf(id)}, null, null, null)) {
            if (!c.moveToFirst()) return null;
            Schedule s = map(c);
            loadChildren(s);
            return s;
        }
    }

    public List<Schedule> listForUser(long userId) {
        List<Schedule> out = new ArrayList<>();
        try (Cursor c = db.readable().query("schedules", null, "user_id=?",
                new String[]{String.valueOf(userId)}, null, null, "created_at DESC")) {
            while (c.moveToNext()) { Schedule s = map(c); out.add(s); }
        }
        for (Schedule s : out) loadChildren(s);
        return out;
    }

    public List<Schedule> listForMedicine(long medicineId) {
        List<Schedule> out = new ArrayList<>();
        try (Cursor c = db.readable().query("schedules", null, "medicine_id=?",
                new String[]{String.valueOf(medicineId)}, null, null, "created_at DESC")) {
            while (c.moveToNext()) out.add(map(c));
        }
        for (Schedule s : out) loadChildren(s);
        return out;
    }

    /** Active schedules for medicines that can generate doses. */
    public List<Schedule> listActiveForGeneration(long userId) {
        List<Schedule> out = new ArrayList<>();
        String sql = "SELECT sc.* FROM schedules sc JOIN medicines me ON me.id=sc.medicine_id " +
                "WHERE sc.user_id=? AND sc.is_active=1 AND me.is_active=1 AND me.is_paused=0";
        try (Cursor c = db.readable().rawQuery(sql, new String[]{String.valueOf(userId)})) {
            while (c.moveToNext()) out.add(map(c));
        }
        for (Schedule s : out) loadChildren(s);
        return out;
    }

    public void delete(long id) {
        db.writable().delete("schedules", "id=?", new String[]{String.valueOf(id)});
    }

    private void writeChildren(android.database.sqlite.SQLiteDatabase w, Schedule s) {
        if (s.weekdays != null) {
            for (Integer wd : s.weekdays) {
                ContentValues cv = new ContentValues();
                cv.put("schedule_id", s.id);
                cv.put("weekday", wd);
                w.insertWithOnConflict("schedule_days", null, cv,
                        android.database.sqlite.SQLiteDatabase.CONFLICT_IGNORE);
            }
        }
        if (s.times != null) {
            for (ScheduleTime t : s.times) {
                ContentValues cv = new ContentValues();
                cv.put("schedule_id", s.id);
                cv.put("scheduled_time", CursorUtils.fmtTime(t.scheduledTime));
                cv.put("dose_amount", CursorUtils.fmtDecimal(t.doseAmount));
                cv.put("dose_unit", t.doseUnit);
                cv.put("instructions", t.instructions);
                // Capture the generated row id so dose generation can reference
                // schedule_time_id correctly (otherwise the FK would point at 0).
                t.id = w.insert("schedule_times", null, cv);
            }
        }
    }

    private void loadChildren(Schedule s) {
        s.weekdays.clear();
        try (Cursor c = db.readable().query("schedule_days", new String[]{"weekday"},
                "schedule_id=?", new String[]{String.valueOf(s.id)}, null, null, "weekday ASC")) {
            while (c.moveToNext()) s.weekdays.add(c.getInt(0));
        }
        s.times.clear();
        try (Cursor c = db.readable().query("schedule_times", null,
                "schedule_id=?", new String[]{String.valueOf(s.id)}, null, null, "scheduled_time ASC")) {
            while (c.moveToNext()) {
                ScheduleTime t = new ScheduleTime();
                t.id = c.getLong(c.getColumnIndexOrThrow("id"));
                t.scheduleId = s.id;
                t.scheduledTime = CursorUtils.getLocalTime(c, "scheduled_time");
                t.doseAmount = CursorUtils.getDecimal(c, "dose_amount");
                t.doseUnit = CursorUtils.getString(c, "dose_unit");
                t.instructions = CursorUtils.getString(c, "instructions");
                s.times.add(t);
            }
        }
    }

    private ContentValues toValues(Schedule s) {
        ContentValues cv = new ContentValues();
        cv.put("medicine_id", s.medicineId);
        cv.put("user_id", s.userId);
        cv.put("schedule_type", s.scheduleType.code);
        cv.put("start_date", CursorUtils.fmtDate(s.startDate));
        cv.put("end_date", CursorUtils.fmtDate(s.endDate));
        cv.put("interval_hours", s.intervalHours);
        cv.put("timezone", s.timezone);
        cv.put("is_active", s.isActive ? 1 : 0);
        return cv;
    }

    private Schedule map(Cursor c) {
        Schedule s = new Schedule();
        s.id = c.getLong(c.getColumnIndexOrThrow("id"));
        s.medicineId = c.getLong(c.getColumnIndexOrThrow("medicine_id"));
        s.userId = c.getLong(c.getColumnIndexOrThrow("user_id"));
        s.scheduleType = ScheduleType.fromCode(CursorUtils.getString(c, "schedule_type"));
        s.startDate = CursorUtils.getDate(c, "start_date");
        s.endDate = CursorUtils.getDate(c, "end_date");
        s.intervalHours = CursorUtils.getInt(c, "interval_hours");
        s.timezone = CursorUtils.getString(c, "timezone");
        s.isActive = CursorUtils.getBool(c, "is_active");
        s.createdAt = c.getLong(c.getColumnIndexOrThrow("created_at"));
        s.updatedAt = c.getLong(c.getColumnIndexOrThrow("updated_at"));
        return s;
    }
}
