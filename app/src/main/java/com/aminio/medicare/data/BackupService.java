package com.aminio.medicare.data;

import android.content.Context;
import android.database.Cursor;

import com.aminio.medicare.model.AppNotification;
import com.aminio.medicare.model.AuditLog;
import com.aminio.medicare.model.DoseEvent;
import com.aminio.medicare.model.Inventory;
import com.aminio.medicare.model.InventoryTransaction;
import com.aminio.medicare.model.Medicine;
import com.aminio.medicare.model.Schedule;
import com.aminio.medicare.model.ScheduleTime;
import com.aminio.medicare.model.User;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * Portable JSON backup / restore. The format is versioned and self-describing so a
 * later app version can migrate it. Restoring is done atomically inside a single
 * transaction and never partially applies.
 */
public class BackupService {

    public static final int FORMAT_VERSION = 1;

    /** Serialisable snapshot of the whole database. */
    public static final class Snapshot {
        public int formatVersion = FORMAT_VERSION;
        public long exportedAt = System.currentTimeMillis();
        public List<User> users = new ArrayList<>();
        public List<Medicine> medicines = new ArrayList<>();
        public List<Schedule> schedules = new ArrayList<>();
        public List<ScheduleTime> scheduleTimes = new ArrayList<>();
        public List<DoseEvent> doses = new ArrayList<>();
        public List<Inventory> inventory = new ArrayList<>();
        public List<InventoryTransaction> transactions = new ArrayList<>();
        public List<AppNotification> notifications = new ArrayList<>();
        public List<AuditLog> audit = new ArrayList<>();
    }

    private final Database db;
    private final Gson gson = new GsonBuilder().serializeNulls().setPrettyPrinting().create();

    public BackupService(Database db) { this.db = db; }

    public String exportJson() {
        Snapshot s = collect();
        return gson.toJson(s);
    }

    public void writeTo(Context ctx, android.net.Uri uri) throws java.io.IOException {
        try (OutputStream os = ctx.getContentResolver().openOutputStream(uri, "wt")) {
            os.write(exportJson().getBytes(StandardCharsets.UTF_8));
        }
    }

    public Snapshot collect() {
        Snapshot s = new Snapshot();
        s.users = new UserRepository(db).listAll();
        for (User u : s.users) u.passwordHash = u.passwordHash; // kept; backups are sensitive
        try (Cursor c = db.readable().rawQuery("SELECT * FROM medicines", null)) {
            MedicineRepository m = new MedicineRepository(db);
            while (c.moveToNext()) {
                Medicine med = m.findById(c.getLong(0));
                if (med != null) s.medicines.add(med);
            }
        }
        ScheduleRepository sr = new ScheduleRepository(db);
        try (Cursor c = db.readable().rawQuery("SELECT id FROM schedules", null)) {
            while (c.moveToNext()) { Schedule sc = sr.findById(c.getLong(0)); if (sc != null) s.schedules.add(sc); }
        }
        try (Cursor c = db.readable().rawQuery("SELECT id FROM schedule_times", null)) {
            ScheduleRepository tmp = new ScheduleRepository(db);
            while (c.moveToNext()) { /* times are captured within schedule children */ }
        }
        // Times: gather from loaded schedules
        for (Schedule sc : s.schedules) for (ScheduleTime t : sc.times) s.scheduleTimes.add(t);

        DoseRepository dr = new DoseRepository(db);
        try (Cursor c = db.readable().rawQuery("SELECT user_id, id FROM dose_events", null)) {
            while (c.moveToNext()) { DoseEvent d = dr.findById(c.getLong(0), c.getLong(1)); if (d != null) s.doses.add(d); }
        }
        InventoryRepository ir = new InventoryRepository(db);
        try (Cursor c = db.readable().rawQuery("SELECT DISTINCT user_id FROM inventory", null)) {
            List<Long> userIds = new ArrayList<>();
            while (c.moveToNext()) userIds.add(c.getLong(0));
            for (long uid : userIds) s.inventory.addAll(ir.listForUser(uid));
        }
        try (Cursor c = db.readable().rawQuery("SELECT * FROM inventory_transactions ORDER BY id", null)) {
            while (c.moveToNext()) {
                InventoryTransaction t = new InventoryTransaction();
                t.id = c.getLong(c.getColumnIndexOrThrow("id"));
                t.inventoryId = c.getLong(c.getColumnIndexOrThrow("inventory_id"));
                t.userId = c.getLong(c.getColumnIndexOrThrow("user_id"));
                t.transactionType = com.aminio.medicare.model.Enums.InventoryTransactionType.fromCode(
                        CursorUtils.getString(c, "transaction_type"));
                t.quantityChange = CursorUtils.getDecimal(c, "quantity_change");
                t.balanceAfter = CursorUtils.getDecimal(c, "balance_after");
                t.unit = CursorUtils.getString(c, "unit");
                t.doseEventId = CursorUtils.getLong(c, "dose_event_id");
                t.reason = CursorUtils.getString(c, "reason");
                t.createdAt = c.getLong(c.getColumnIndexOrThrow("created_at"));
                s.transactions.add(t);
            }
        }
        try (Cursor c = db.readable().rawQuery("SELECT DISTINCT user_id FROM notifications", null)) {
            List<Long> userIds = new ArrayList<>();
            while (c.moveToNext()) userIds.add(c.getLong(0));
            NotificationRepository nr = new NotificationRepository(db);
            for (long uid : userIds) s.notifications.addAll(nr.list(uid, false, 100000));
        }
        s.audit = new AuditRepository(db).list(100000, 0);
        return s;
    }

    /** Validate a JSON string parses to a supported snapshot. */
    public Snapshot parse(String json) {
        Snapshot s = gson.fromJson(json, Snapshot.class);
        if (s == null || s.formatVersion > FORMAT_VERSION) {
            throw new IllegalArgumentException("Unsupported or corrupt backup format");
        }
        return s;
    }

    public String readFrom(Context ctx, android.net.Uri uri) throws java.io.IOException {
        try (BufferedReader r = new BufferedReader(
                new InputStreamReader(ctx.getContentResolver().openInputStream(uri), StandardCharsets.UTF_8))) {
            StringBuilder sb = new StringBuilder();
            String line;
            while ((line = r.readLine()) != null) sb.append(line).append('\n');
            return sb.toString();
        }
    }

    /** Replace the entire database with the snapshot, atomically. */
    public void restore(Snapshot s) {
        android.database.sqlite.SQLiteDatabase w = db.writable();
        w.beginTransaction();
        try {
            for (String t : new String[]{"inventory_transactions", "inventory", "dose_events",
                    "schedule_revisions", "schedule_times", "schedule_days", "schedules",
                    "medicines", "notifications", "audit_logs", "users", "system_settings"}) {
                w.delete(t, null, null);
            }
            long now = System.currentTimeMillis();
            for (User u : s.users) {
                android.content.ContentValues cv = new android.content.ContentValues();
                cv.put("id", u.id);
                cv.put("first_name", u.firstName);
                cv.put("last_name", u.lastName);
                cv.put("username", u.username);
                cv.put("email", u.email);
                cv.put("phone", u.phone);
                cv.put("password_hash", u.passwordHash);
                cv.put("role", u.role.code);
                cv.put("account_status", u.accountStatus.code);
                cv.put("timezone", u.timezone);
                cv.put("language", u.language);
                cv.put("date_format", u.dateFormat);
                cv.put("time_format", u.timeFormat);
                cv.put("theme", u.theme);
                cv.put("notification_preferences_json", u.notificationPreferencesJson);
                cv.put("failed_login_count", u.failedLoginCount);
                cv.put("created_at", u.createdAt == 0 ? now : u.createdAt);
                cv.put("updated_at", u.updatedAt == 0 ? now : u.updatedAt);
                w.insert("users", null, cv);
            }
            MedicineRepository mr = new MedicineRepository(db);
            for (Medicine m : s.medicines) mr.insert(m);
            ScheduleRepository sr = new ScheduleRepository(db);
            for (Schedule sc : s.schedules) sr.insert(sc);
            InventoryRepository ir = new InventoryRepository(db);
            for (Inventory inv : s.inventory) {
                android.content.ContentValues cv = new android.content.ContentValues();
                cv.put("medicine_id", inv.medicineId);
                cv.put("user_id", inv.userId);
                cv.put("inventory_type", inv.inventoryType.code);
                cv.put("initial_quantity", inv.initialQuantity.toPlainString());
                cv.put("current_quantity", inv.currentQuantity.toPlainString());
                cv.put("unit", inv.unit);
                cv.put("low_stock_threshold", CursorUtils.fmtDecimal(inv.lowStockThreshold));
                cv.put("version", inv.version);
                cv.put("updated_at", inv.updatedAt == 0 ? now : inv.updatedAt);
                w.insert("inventory", null, cv);
            }
            for (InventoryTransaction t : s.transactions) {
                android.content.ContentValues cv = new android.content.ContentValues();
                cv.put("id", t.id);
                cv.put("inventory_id", t.inventoryId);
                cv.put("user_id", t.userId);
                cv.put("transaction_type", t.transactionType.code);
                cv.put("quantity_change", t.quantityChange.toPlainString());
                cv.put("balance_after", t.balanceAfter.toPlainString());
                cv.put("unit", t.unit);
                if (t.doseEventId == null) cv.putNull("dose_event_id"); else cv.put("dose_event_id", t.doseEventId);
                cv.put("reason", t.reason);
                cv.put("created_at", t.createdAt == 0 ? now : t.createdAt);
                w.insert("inventory_transactions", null, cv);
            }
            // Doses last (they reference medicines/schedules).
            for (DoseEvent d : s.doses) {
                android.content.ContentValues cv = new android.content.ContentValues();
                cv.put("medicine_id", d.medicineId);
                if (d.scheduleId == null) cv.putNull("schedule_id"); else cv.put("schedule_id", d.scheduleId);
                if (d.scheduleTimeId == null) cv.putNull("schedule_time_id"); else cv.put("schedule_time_id", d.scheduleTimeId);
                cv.put("user_id", d.userId);
                cv.put("scheduled_at", d.scheduledAt);
                cv.put("status", d.status.code);
                if (d.actualTakenAt == null) cv.putNull("actual_taken_at"); else cv.put("actual_taken_at", d.actualTakenAt);
                if (d.markedForgottenAt == null) cv.putNull("marked_forgotten_at"); else cv.put("marked_forgotten_at", d.markedForgottenAt);
                if (d.markedSkippedAt == null) cv.putNull("marked_skipped_at"); else cv.put("marked_skipped_at", d.markedSkippedAt);
                cv.put("quantity_consumed", CursorUtils.fmtDecimal(d.quantityConsumed));
                cv.put("quantity_consumed_unit", d.quantityConsumedUnit);
                cv.put("notes", d.notes);
                cv.put("is_manual", d.isManual ? 1 : 0);
                cv.put("created_at", d.createdAt == 0 ? now : d.createdAt);
                cv.put("updated_at", d.updatedAt == 0 ? now : d.updatedAt);
                w.insert("dose_events", null, cv);
            }
            NotificationRepository nr = new NotificationRepository(db);
            for (AppNotification n : s.notifications)
                nr.insert(n.userId, n.type, n.title, n.message, n.relatedMedicineId, n.relatedDoseId, n.dedupeKey);
            w.setTransactionSuccessful();
        } finally {
            w.endTransaction();
        }
    }
}
