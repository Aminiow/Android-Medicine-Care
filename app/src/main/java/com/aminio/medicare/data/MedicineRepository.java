package com.aminio.medicare.data;

import android.content.ContentValues;
import android.database.Cursor;

import com.aminio.medicare.model.Enums.MedicineCategory;
import com.aminio.medicare.model.Medicine;

import java.util.ArrayList;
import java.util.List;

/** Medicine CRUD. Archived medicines (is_active=0) are hidden from the default list. */
public class MedicineRepository {

    private final Database db;

    public MedicineRepository(Database db) { this.db = db; }

    public long insert(Medicine m) {
        long now = System.currentTimeMillis();
        ContentValues cv = toValues(m);
        cv.put("created_at", now);
        cv.put("updated_at", now);
        return db.writable().insert("medicines", null, cv);
    }

    public void update(Medicine m) {
        ContentValues cv = toValues(m);
        cv.put("updated_at", System.currentTimeMillis());
        db.writable().update("medicines", cv, "id=?", new String[]{String.valueOf(m.id)});
    }

    public void setActive(long id, boolean active) {
        ContentValues cv = new ContentValues();
        cv.put("is_active", active ? 1 : 0);
        if (!active) cv.put("archived_at", System.currentTimeMillis());
        else cv.putNull("archived_at");
        cv.put("updated_at", System.currentTimeMillis());
        db.writable().update("medicines", cv, "id=?", new String[]{String.valueOf(id)});
    }

    public void setPaused(long id, boolean paused) {
        ContentValues cv = new ContentValues();
        cv.put("is_paused", paused ? 1 : 0);
        cv.put("updated_at", System.currentTimeMillis());
        db.writable().update("medicines", cv, "id=?", new String[]{String.valueOf(id)});
    }

    public Medicine findById(long id) {
        try (Cursor c = db.readable().query("medicines", null, "id=?",
                new String[]{String.valueOf(id)}, null, null, null)) {
            return c.moveToFirst() ? map(c) : null;
        }
    }

    public List<Medicine> listForUser(long userId, boolean includeArchived) {
        String where = "user_id=?" + (includeArchived ? "" : " AND is_active=1");
        List<Medicine> out = new ArrayList<>();
        try (Cursor c = db.readable().query("medicines", null, where,
                new String[]{String.valueOf(userId)}, null, null,
                "name COLLATE NOCASE ASC")) {
            while (c.moveToNext()) out.add(map(c));
        }
        return out;
    }

    public List<Medicine> listActiveGenerating(long userId) {
        List<Medicine> out = new ArrayList<>();
        try (Cursor c = db.readable().query("medicines", null,
                "user_id=? AND is_active=1 AND is_paused=0",
                new String[]{String.valueOf(userId)}, null, null, "name COLLATE NOCASE ASC")) {
            while (c.moveToNext()) out.add(map(c));
        }
        return out;
    }

    /** Hard delete. Callers must ensure no dose history references it (FK is RESTRICT). */
    public int delete(long id) {
        return db.writable().delete("medicines", "id=?", new String[]{String.valueOf(id)});
    }

    public boolean hasDoseHistory(long medicineId) {
        try (Cursor c = db.readable().rawQuery(
                "SELECT 1 FROM dose_events WHERE medicine_id=? LIMIT 1",
                new String[]{String.valueOf(medicineId)})) {
            return c.moveToFirst();
        }
    }

    private ContentValues toValues(Medicine m) {
        ContentValues cv = new ContentValues();
        cv.put("user_id", m.userId);
        cv.put("name", m.name);
        cv.put("generic_name", m.genericName);
        cv.put("brand_name", m.brandName);
        cv.put("category", m.category.code);
        cv.put("description", m.description);
        cv.put("instructions", m.instructions);
        cv.put("notes", m.notes);
        cv.put("image_path", m.imagePath);
        cv.put("dose_amount", CursorUtils.fmtDecimal(m.doseAmount));
        cv.put("dose_unit", m.doseUnit);
        cv.put("administration_method", m.administrationMethod);
        cv.put("max_daily_amount", CursorUtils.fmtDecimal(m.maxDailyAmount));
        cv.put("min_interval_minutes", m.minIntervalMinutes);
        cv.put("missed_dose_instructions", m.missedDoseInstructions);
        cv.put("is_active", m.isActive ? 1 : 0);
        cv.put("is_paused", m.isPaused ? 1 : 0);
        if (m.archivedAt == null) cv.putNull("archived_at"); else cv.put("archived_at", m.archivedAt);
        return cv;
    }

    private Medicine map(Cursor c) {
        Medicine m = new Medicine();
        m.id = c.getLong(c.getColumnIndexOrThrow("id"));
        m.userId = c.getLong(c.getColumnIndexOrThrow("user_id"));
        m.name = CursorUtils.getString(c, "name");
        m.genericName = CursorUtils.getString(c, "generic_name");
        m.brandName = CursorUtils.getString(c, "brand_name");
        m.category = MedicineCategory.fromCode(CursorUtils.getString(c, "category"));
        m.description = CursorUtils.getString(c, "description");
        m.instructions = CursorUtils.getString(c, "instructions");
        m.notes = CursorUtils.getString(c, "notes");
        m.imagePath = CursorUtils.getString(c, "image_path");
        m.doseAmount = CursorUtils.getDecimal(c, "dose_amount");
        m.doseUnit = CursorUtils.getString(c, "dose_unit");
        m.administrationMethod = CursorUtils.getString(c, "administration_method");
        m.maxDailyAmount = CursorUtils.getDecimal(c, "max_daily_amount");
        m.minIntervalMinutes = CursorUtils.getInt(c, "min_interval_minutes");
        m.missedDoseInstructions = CursorUtils.getString(c, "missed_dose_instructions");
        m.isActive = CursorUtils.getBool(c, "is_active");
        m.isPaused = CursorUtils.getBool(c, "is_paused");
        m.archivedAt = CursorUtils.getLong(c, "archived_at");
        m.createdAt = c.getLong(c.getColumnIndexOrThrow("created_at"));
        m.updatedAt = c.getLong(c.getColumnIndexOrThrow("updated_at"));
        return m;
    }
}
