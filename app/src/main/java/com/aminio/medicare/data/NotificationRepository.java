package com.aminio.medicare.data;

import android.content.ContentValues;
import android.content.ContentResolver;
import android.database.Cursor;

import com.aminio.medicare.model.AppNotification;
import com.aminio.medicare.model.Enums.NotificationType;

import java.util.ArrayList;
import java.util.List;

/**
 * In-app notification inbox. Insert is idempotent via the unique dedupe_key
 * (INSERT OR IGNORE semantics), so repeated scheduler passes never duplicate alerts.
 */
public class NotificationRepository {

    private final Database db;

    public NotificationRepository(Database db) { this.db = db; }

    /** @return true if a new row was created, false if deduped. */
    public boolean insert(long userId, NotificationType type, String title, String message,
                          Long relatedMedicineId, Long relatedDoseId, String dedupeKey) {
        ContentValues cv = new ContentValues();
        cv.put("user_id", userId);
        cv.put("type", type.code);
        cv.put("title", title);
        cv.put("message", message);
        cv.put("is_read", 0);
        if (relatedMedicineId == null) cv.putNull("related_medicine_id"); else cv.put("related_medicine_id", relatedMedicineId);
        if (relatedDoseId == null) cv.putNull("related_dose_id"); else cv.put("related_dose_id", relatedDoseId);
        if (dedupeKey == null) cv.putNull("dedupe_key"); else cv.put("dedupe_key", dedupeKey);
        cv.put("created_at", System.currentTimeMillis());
        long id = db.writable().insertWithOnConflict("notifications", null, cv,
                android.database.sqlite.SQLiteDatabase.CONFLICT_IGNORE);
        return id != -1;
    }

    public List<AppNotification> list(long userId, boolean unreadOnly, int limit) {
        List<AppNotification> out = new ArrayList<>();
        String where = "user_id=?" + (unreadOnly ? " AND is_read=0" : "");
        try (Cursor c = db.readable().query("notifications", null, where,
                new String[]{String.valueOf(userId)}, null, null, "created_at DESC",
                String.valueOf(limit))) {
            while (c.moveToNext()) out.add(map(c));
        }
        return out;
    }

    public int unreadCount(long userId) {
        try (Cursor c = db.readable().rawQuery(
                "SELECT COUNT(*) FROM notifications WHERE user_id=? AND is_read=0",
                new String[]{String.valueOf(userId)})) {
            return c.moveToFirst() ? c.getInt(0) : 0;
        }
    }

    public void markRead(long id) {
        ContentValues cv = new ContentValues();
        cv.put("is_read", 1);
        cv.put("read_at", System.currentTimeMillis());
        db.writable().update("notifications", cv, "id=?", new String[]{String.valueOf(id)});
    }

    public void markAllRead(long userId) {
        ContentValues cv = new ContentValues();
        cv.put("is_read", 1);
        cv.put("read_at", System.currentTimeMillis());
        db.writable().update("notifications", cv, "user_id=? AND is_read=0",
                new String[]{String.valueOf(userId)});
    }

    public void delete(long id) {
        db.writable().delete("notifications", "id=?", new String[]{String.valueOf(id)});
    }

    private AppNotification map(Cursor c) {
        AppNotification n = new AppNotification();
        n.id = c.getLong(c.getColumnIndexOrThrow("id"));
        n.userId = c.getLong(c.getColumnIndexOrThrow("user_id"));
        n.type = NotificationType.fromCode(CursorUtils.getString(c, "type"));
        n.title = CursorUtils.getString(c, "title");
        n.message = CursorUtils.getString(c, "message");
        n.isRead = CursorUtils.getBool(c, "is_read");
        n.readAt = CursorUtils.getLong(c, "read_at");
        n.relatedMedicineId = CursorUtils.getLong(c, "related_medicine_id");
        n.relatedDoseId = CursorUtils.getLong(c, "related_dose_id");
        n.dedupeKey = CursorUtils.getString(c, "dedupe_key");
        n.createdAt = c.getLong(c.getColumnIndexOrThrow("created_at"));
        return n;
    }
}
