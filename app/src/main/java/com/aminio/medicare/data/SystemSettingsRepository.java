package com.aminio.medicare.data;

import android.content.ContentValues;
import android.database.Cursor;

/** Key/value store for non-sensitive app settings (JSON-encoded values). */
public class SystemSettingsRepository {

    private final Database db;

    public SystemSettingsRepository(Database db) { this.db = db; }

    public String get(String key, String def) {
        try (Cursor c = db.readable().query("system_settings", new String[]{"value"},
                "key=?", new String[]{key}, null, null, null)) {
            return c.moveToFirst() ? c.getString(0) : def;
        }
    }

    public void put(String key, String value, String description) {
        ContentValues cv = new ContentValues();
        cv.put("key", key);
        cv.put("value", value);
        cv.put("description", description);
        cv.put("updated_at", System.currentTimeMillis());
        db.writable().insertWithOnConflict("system_settings", null, cv,
                android.database.sqlite.SQLiteDatabase.CONFLICT_REPLACE);
    }

    public int getInt(String key, int def) {
        String v = get(key, null);
        if (v == null) return def;
        try { return Integer.parseInt(v.trim()); } catch (NumberFormatException e) { return def; }
    }
}
