package com.aminio.medicare.data;

import android.content.ContentValues;
import android.database.Cursor;

import com.aminio.medicare.model.AuditLog;

import java.util.ArrayList;
import java.util.List;

/** Append-only audit trail. Callers commit within their own transaction. */
public class AuditRepository {

    private final Database db;

    public AuditRepository(Database db) { this.db = db; }

    /** Append an entry using the writable database (caller manages the transaction). */
    public void record(android.database.sqlite.SQLiteDatabase w, String action,
                       Long actorUserId, Long targetUserId, String resourceType,
                       Long resourceId, String metadataJson) {
        ContentValues cv = new ContentValues();
        if (actorUserId == null) cv.putNull("actor_user_id"); else cv.put("actor_user_id", actorUserId);
        if (targetUserId == null) cv.putNull("target_user_id"); else cv.put("target_user_id", targetUserId);
        cv.put("action", action);
        cv.put("resource_type", resourceType);
        if (resourceId == null) cv.putNull("resource_id"); else cv.put("resource_id", resourceId);
        cv.put("metadata_json", metadataJson);
        cv.put("device", android.os.Build.MODEL);
        cv.put("created_at", System.currentTimeMillis());
        w.insert("audit_logs", null, cv);
    }

    public void record(String action, Long actorUserId, String resourceType,
                       Long resourceId, String metadataJson) {
        record(db.writable(), action, actorUserId, actorUserId, resourceType, resourceId, metadataJson);
    }

    public List<AuditLog> list(int limit, int offset) {
        List<AuditLog> out = new ArrayList<>();
        try (Cursor c = db.readable().rawQuery(
                "SELECT * FROM audit_logs ORDER BY created_at DESC LIMIT ? OFFSET ?",
                new String[]{String.valueOf(limit), String.valueOf(offset)})) {
            while (c.moveToNext()) out.add(map(c));
        }
        return out;
    }

    public List<AuditLog> listForUser(long userId, int limit) {
        List<AuditLog> out = new ArrayList<>();
        try (Cursor c = db.readable().rawQuery(
                "SELECT * FROM audit_logs WHERE actor_user_id=? ORDER BY created_at DESC LIMIT ?",
                new String[]{String.valueOf(userId), String.valueOf(limit)})) {
            while (c.moveToNext()) out.add(map(c));
        }
        return out;
    }

    private AuditLog map(Cursor c) {
        AuditLog a = new AuditLog();
        a.id = c.getLong(c.getColumnIndexOrThrow("id"));
        a.actorUserId = CursorUtils.getLong(c, "actor_user_id");
        a.targetUserId = CursorUtils.getLong(c, "target_user_id");
        a.action = CursorUtils.getString(c, "action");
        a.resourceType = CursorUtils.getString(c, "resource_type");
        a.resourceId = CursorUtils.getLong(c, "resource_id");
        a.metadataJson = CursorUtils.getString(c, "metadata_json");
        a.device = CursorUtils.getString(c, "device");
        a.createdAt = c.getLong(c.getColumnIndexOrThrow("created_at"));
        return a;
    }
}
