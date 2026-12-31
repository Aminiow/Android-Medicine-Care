package com.aminio.medicare.data;

import android.content.ContentValues;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import com.aminio.medicare.domain.AppException;
import com.aminio.medicare.domain.ConstraintViolation;
import com.aminio.medicare.domain.DoseStateMachine;
import com.aminio.medicare.domain.DoseStateMachine.DoseAction;
import com.aminio.medicare.model.DoseEvent;
import com.aminio.medicare.model.Enums.DoseStatus;
import com.aminio.medicare.model.Medicine;
import com.aminio.medicare.model.ScheduleTime;
import com.aminio.medicare.model.User;

import org.json.JSONObject;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Dose business logic: queries plus the atomic mark/correct/manual operations.
 * Mirrors Main5 doses/services.py. Every mutation runs inside a single SQLite
 * transaction together with its inventory + audit writes.
 */
public class DoseRepository {

    private final Database db;
    private final InventoryRepository inventory;
    private final AuditRepository audit;

    public DoseRepository(Database db) {
        this.db = db;
        this.inventory = new InventoryRepository(db);
        this.audit = new AuditRepository(db);
    }

    public AuditRepository auditRepo() { return audit; }
    public InventoryRepository inventoryRepo() { return inventory; }

    // ---------------------------------------------------------------- queries

    public DoseEvent findById(long userId, long doseId) {
        try (Cursor c = db.readable().query("dose_events", null, "id=? AND user_id=?",
                new String[]{String.valueOf(doseId), String.valueOf(userId)}, null, null, null)) {
            return c.moveToFirst() ? map(c) : null;
        }
    }

    public List<DoseEvent> list(long userId, Long medicineId, DoseStatus status,
                                Long startMs, Long endMs, Boolean isManual,
                                int limit, int offset) {
        StringBuilder where = new StringBuilder("user_id=?");
        List<String> args = new ArrayList<>();
        args.add(String.valueOf(userId));
        if (medicineId != null) { where.append(" AND medicine_id=?"); args.add(String.valueOf(medicineId)); }
        if (status != null) { where.append(" AND status=?"); args.add(status.code); }
        if (startMs != null) { where.append(" AND scheduled_at>=?"); args.add(String.valueOf(startMs)); }
        if (endMs != null) { where.append(" AND scheduled_at<?"); args.add(String.valueOf(endMs)); }
        if (isManual != null) { where.append(" AND is_manual=?"); args.add(isManual ? "1" : "0"); }
        String sql = "SELECT de.*, m.name AS medicine_name FROM dose_events de " +
                "JOIN medicines m ON m.id=de.medicine_id WHERE " + where +
                " ORDER BY de.scheduled_at DESC" +
                (limit > 0 ? " LIMIT " + limit + " OFFSET " + offset : "");
        List<DoseEvent> out = new ArrayList<>();
        try (Cursor c = db.readable().rawQuery(sql, args.toArray(new String[0]))) {
            while (c.moveToNext()) out.add(map(c));
        }
        return out;
    }

    /** Doses within the user's local day, ascending. */
    public List<DoseEvent> getToday(User user) {
        ZoneId tz = zone(user);
        LocalDate today = Instant.ofEpochMilli(System.currentTimeMillis()).atZone(tz).toLocalDate();
        long start = todayStartUtc(tz, today);
        long end = todayStartUtc(tz, today.plusDays(1));
        return listInRange(user.id, start, end, true);
    }

    public List<DoseEvent> getUpcoming(User user, int days) {
        long now = System.currentTimeMillis();
        long end = now + days * 86_400_000L;
        List<DoseEvent> out = new ArrayList<>();
        String sql = "SELECT de.*, m.name AS medicine_name FROM dose_events de " +
                "JOIN medicines m ON m.id=de.medicine_id " +
                "WHERE de.user_id=? AND de.status='upcoming' AND de.scheduled_at>=? AND de.scheduled_at<? " +
                "ORDER BY de.scheduled_at ASC";
        try (Cursor c = db.readable().rawQuery(sql,
                new String[]{String.valueOf(user.id), String.valueOf(now), String.valueOf(end)})) {
            while (c.moveToNext()) out.add(map(c));
        }
        return out;
    }

    public List<DoseEvent> listInRange(long userId, long startMs, long endMs, boolean asc) {
        List<DoseEvent> out = new ArrayList<>();
        String sql = "SELECT de.*, m.name AS medicine_name FROM dose_events de " +
                "JOIN medicines m ON m.id=de.medicine_id " +
                "WHERE de.user_id=? AND de.scheduled_at>=? AND de.scheduled_at<? ORDER BY de.scheduled_at " +
                (asc ? "ASC" : "DESC");
        try (Cursor c = db.readable().rawQuery(sql,
                new String[]{String.valueOf(userId), String.valueOf(startMs), String.valueOf(endMs)})) {
            while (c.moveToNext()) out.add(map(c));
        }
        return out;
    }

    // ------------------------------------------------------------- constraints

    public List<ConstraintViolation> checkConstraints(User user, Medicine medicine,
                                                      BigDecimal proposedQty, long proposedAtMs,
                                                      Long excludeDoseId) {
        List<ConstraintViolation> out = new ArrayList<>();
        if (medicine == null) return out;
        ZoneId tz = zone(user);

        if (medicine.maxDailyAmount != null && proposedQty != null) {
            LocalDate day = Instant.ofEpochMilli(proposedAtMs).atZone(tz).toLocalDate();
            long dayStart = todayStartUtc(tz, day);
            long dayEnd = todayStartUtc(tz, day.plusDays(1));
            BigDecimal current = sumTakenQuantity(user.id, medicine.id, dayStart, dayEnd, excludeDoseId);
            BigDecimal total = current.add(proposedQty);
            if (total.compareTo(medicine.maxDailyAmount) > 0) {
                String unit = medicine.doseUnit == null ? "units" : medicine.doseUnit;
                out.add(new ConstraintViolation("DAILY_LIMIT_EXCEEDED",
                        "This would bring today's total for " + medicine.name + " to "
                                + total.toPlainString() + " " + unit + ", which exceeds your configured "
                                + "maximum of " + medicine.maxDailyAmount.toPlainString() + " " + unit
                                + " per day. Medicare is not a medical adviser. Please follow your "
                                + "medication leaflet or contact a pharmacist or doctor before taking more.",
                        ConstraintViolation.Severity.BLOCK));
            }
        }

        if (medicine.minIntervalMinutes != null && medicine.minIntervalMinutes > 0) {
            Long lastTaken = lastTakenBefore(user.id, medicine.id, proposedAtMs, excludeDoseId);
            if (lastTaken != null) {
                long elapsedMin = (proposedAtMs - lastTaken) / 60000L;
                if (elapsedMin < medicine.minIntervalMinutes) {
                    out.add(new ConstraintViolation("MIN_INTERVAL_VIOLATED",
                            "It has been " + elapsedMin + " minute(s) since your last recorded dose of "
                                    + medicine.name + ". Your configured minimum interval is "
                                    + medicine.minIntervalMinutes + " minutes. Medicare is not a medical "
                                    + "adviser. Please follow your medication leaflet or contact a "
                                    + "pharmacist or doctor before taking more.",
                            ConstraintViolation.Severity.BLOCK));
                }
            }
        }
        return out;
    }

    private void raiseOnBlocking(List<ConstraintViolation> violations) {
        for (ConstraintViolation v : violations) {
            if (v.isBlock()) {
                List<ConstraintViolation> blocks = new ArrayList<>();
                for (ConstraintViolation x : violations) if (x.isBlock()) blocks.add(x);
                throw new AppException.Conflict(v.message, blocks);
            }
        }
    }

    // ------------------------------------------------------------ mark actions

    public DoseEvent markTaken(User user, long doseId, BigDecimal quantity, String unit,
                               String notes, boolean force) {
        SQLiteDatabase w = db.writable();
        w.beginTransaction();
        try {
            DoseEvent dose = lockDose(w, user.id, doseId);
            Medicine med = new MedicineRepository(db).findById(dose.medicineId);
            try {
                DoseStateMachine.validateMark(dose.status, DoseAction.TAKEN);
            } catch (AppException.Validation e) {
                if (dose.status != DoseStatus.UPCOMING) {
                    throw new AppException.Conflict("This dose is already '" + dose.status.code
                            + "'. Use correction to change it.");
                }
                throw e;
            }
            String before = snapshot(dose);
            BigDecimal qty = quantity;
            String u = unit;
            if (qty == null) {
                Resolved ru = resolveQuantityAndUnit(w, dose, med);
                qty = ru.qty; u = ru.unit;
            } else if (u == null || u.isEmpty()) {
                u = med != null ? med.doseUnit : null;
            }
            long now = System.currentTimeMillis();
            List<ConstraintViolation> violations = checkConstraints(user, med, qty, now, dose.id);
            if (violations != null && !violations.isEmpty()) {
                if (!force) raiseOnBlocking(violations);
                else audit.record(w, "dose.constraint_overridden", user.id, user.id,
                        "dose_event", dose.id, json("violations", violations.size()));
            }
            if (qty != null && u != null) inventory.consumeForDose(w, dose, qty, u);

            ContentValues cv = new ContentValues();
            cv.put("status", DoseStatus.TAKEN.code);
            cv.put("actual_taken_at", now);
            cv.putNull("marked_forgotten_at");
            cv.putNull("marked_skipped_at");
            cv.put("quantity_consumed", CursorUtils.fmtDecimal(qty));
            cv.put("quantity_consumed_unit", u);
            if (notes != null) cv.put("notes", notes.trim().isEmpty() ? null : notes.trim());
            cv.put("updated_at", now);
            w.update("dose_events", cv, "id=?", new String[]{String.valueOf(dose.id)});

            audit.record(w, "dose.taken", user.id, user.id, "dose_event", dose.id,
                    json("before", before, "after", snapshotReloaded(w, dose.id), "forced", force));
            w.setTransactionSuccessful();
        } finally {
            w.endTransaction();
        }
        return findById(user.id, doseId);
    }

    public DoseEvent markForgotten(User user, long doseId, String notes) {
        SQLiteDatabase w = db.writable();
        w.beginTransaction();
        try {
            DoseEvent dose = lockDose(w, user.id, doseId);
            try {
                DoseStateMachine.validateMark(dose.status, DoseAction.FORGOTTEN);
            } catch (AppException.Validation e) {
                if (dose.status != DoseStatus.UPCOMING) {
                    throw new AppException.Conflict("This dose is already '" + dose.status.code
                            + "'. Use correction to change it.");
                }
                throw e;
            }
            long now = System.currentTimeMillis();
            ContentValues cv = new ContentValues();
            cv.put("status", DoseStatus.FORGOTTEN.code);
            cv.put("marked_forgotten_at", now);
            cv.putNull("actual_taken_at");
            cv.putNull("marked_skipped_at");
            if (notes != null) cv.put("notes", notes.trim().isEmpty() ? null : notes.trim());
            cv.put("updated_at", now);
            w.update("dose_events", cv, "id=?", new String[]{String.valueOf(dose.id)});
            audit.record(w, "dose.forgotten", user.id, user.id, "dose_event", dose.id,
                    json("after", snapshotReloaded(w, dose.id)));
            w.setTransactionSuccessful();
        } finally { w.endTransaction(); }
        return findById(user.id, doseId);
    }

    public DoseEvent markSkipped(User user, long doseId, String reason, String notes) {
        SQLiteDatabase w = db.writable();
        w.beginTransaction();
        try {
            DoseEvent dose = lockDose(w, user.id, doseId);
            try {
                DoseStateMachine.validateMark(dose.status, DoseAction.SKIPPED);
            } catch (AppException.Validation e) {
                if (dose.status != DoseStatus.UPCOMING) {
                    throw new AppException.Conflict("This dose is already '" + dose.status.code
                            + "'. Use correction to change it.");
                }
                throw e;
            }
            long now = System.currentTimeMillis();
            String noteVal = reason != null ? reason : notes;
            ContentValues cv = new ContentValues();
            cv.put("status", DoseStatus.SKIPPED.code);
            cv.put("marked_skipped_at", now);
            cv.putNull("actual_taken_at");
            cv.putNull("marked_forgotten_at");
            if (noteVal != null) cv.put("notes", noteVal.trim().isEmpty() ? null : noteVal.trim());
            cv.put("updated_at", now);
            w.update("dose_events", cv, "id=?", new String[]{String.valueOf(dose.id)});
            audit.record(w, "dose.skipped", user.id, user.id, "dose_event", dose.id,
                    json("after", snapshotReloaded(w, dose.id), "reason", noteVal));
            w.setTransactionSuccessful();
        } finally { w.endTransaction(); }
        return findById(user.id, doseId);
    }

    public DoseEvent cancel(User user, long doseId) {
        SQLiteDatabase w = db.writable();
        w.beginTransaction();
        try {
            DoseEvent dose = lockDose(w, user.id, doseId);
            DoseStateMachine.validateMark(dose.status, DoseAction.CANCEL);
            long now = System.currentTimeMillis();
            ContentValues cv = new ContentValues();
            cv.put("status", DoseStatus.CANCELLED.code);
            cv.put("updated_at", now);
            w.update("dose_events", cv, "id=?", new String[]{String.valueOf(dose.id)});
            audit.record(w, "dose.cancelled", user.id, user.id, "dose_event", dose.id,
                    json("after", snapshotReloaded(w, dose.id)));
            w.setTransactionSuccessful();
        } finally { w.endTransaction(); }
        return findById(user.id, doseId);
    }

    public DoseEvent correct(User user, long doseId, DoseStatus newStatus,
                             BigDecimal quantity, String unit, String notes,
                             String correctionReason, boolean force) {
        SQLiteDatabase w = db.writable();
        w.beginTransaction();
        try {
            DoseEvent dose = lockDose(w, user.id, doseId);
            if (newStatus == null) newStatus = dose.status;
            DoseStateMachine.validateCorrection(dose.status, newStatus);
            Medicine med = new MedicineRepository(db).findById(dose.medicineId);
            long now = System.currentTimeMillis();
            BigDecimal newQty = dose.quantityConsumed;
            String newUnit = dose.quantityConsumedUnit;
            if (quantity != null) newQty = quantity;
            if (unit != null && !unit.isEmpty()) newUnit = unit;
            if (newStatus == DoseStatus.TAKEN && newQty == null) {
                Resolved ru = resolveQuantityAndUnit(w, dose, med);
                newQty = ru.qty; newUnit = ru.unit;
            }
            if (newStatus == DoseStatus.TAKEN && newQty != null) {
                long proposedAt = dose.actualTakenAt != null ? dose.actualTakenAt : now;
                List<ConstraintViolation> violations =
                        checkConstraints(user, med, newQty, proposedAt, dose.id);
                if (!violations.isEmpty()) {
                    if (!force) raiseOnBlocking(violations);
                    else audit.record(w, "dose.constraint_overridden", user.id, user.id,
                            "dose_event", dose.id, json("context", "correction"));
                }
            }
            DoseStatus old = dose.status;
            if (old == DoseStatus.TAKEN && newStatus != DoseStatus.TAKEN) {
                inventory.reverseDoseConsumption(w, dose, "Corrected from TAKEN to " + newStatus.code);
                newQty = null; newUnit = null;
            } else if (old != DoseStatus.TAKEN && newStatus == DoseStatus.TAKEN) {
                if (newQty != null && newUnit != null)
                    inventory.correctConsumption(w, dose, newQty, newUnit,
                            "Corrected from " + old.code + " to TAKEN");
            } else if (old == DoseStatus.TAKEN && newStatus == DoseStatus.TAKEN) {
                if (newQty != null && newUnit != null)
                    inventory.correctConsumption(w, dose, newQty, newUnit, "Corrected quantity");
            }

            ContentValues cv = new ContentValues();
            cv.put("status", newStatus.code);
            cv.put("updated_at", now);
            switch (newStatus) {
                case TAKEN:
                    if (dose.actualTakenAt == null) cv.put("actual_taken_at", now);
                    cv.putNull("marked_forgotten_at");
                    cv.putNull("marked_skipped_at");
                    cv.put("quantity_consumed", CursorUtils.fmtDecimal(newQty));
                    cv.put("quantity_consumed_unit", newUnit);
                    break;
                case FORGOTTEN:
                    if (dose.markedForgottenAt == null) cv.put("marked_forgotten_at", now);
                    cv.putNull("actual_taken_at");
                    cv.putNull("marked_skipped_at");
                    cv.putNull("quantity_consumed");
                    cv.putNull("quantity_consumed_unit");
                    break;
                case SKIPPED:
                    if (dose.markedSkippedAt == null) cv.put("marked_skipped_at", now);
                    cv.putNull("actual_taken_at");
                    cv.putNull("marked_forgotten_at");
                    cv.putNull("quantity_consumed");
                    cv.putNull("quantity_consumed_unit");
                    break;
                default:
                    break;
            }
            String finalNotes = notes;
            if (correctionReason != null && !correctionReason.trim().isEmpty()) {
                String extra = "[correction] " + correctionReason.trim();
                finalNotes = (notes != null && !notes.trim().isEmpty()) ? notes.trim() + "\n" + extra : extra;
            }
            if (finalNotes != null) cv.put("notes", finalNotes.trim().isEmpty() ? null : finalNotes.trim());
            w.update("dose_events", cv, "id=?", new String[]{String.valueOf(dose.id)});
            audit.record(w, "dose.corrected", user.id, user.id, "dose_event", dose.id,
                    json("before", old.code, "after", newStatus.code,
                            "reason", correctionReason, "forced", force));
            w.setTransactionSuccessful();
        } finally { w.endTransaction(); }
        return findById(user.id, doseId);
    }

    public DoseEvent recordManual(User user, long medicineId, BigDecimal quantity, String unit,
                                  Long takenAtMs, String notes, boolean force) {
        Medicine med = new MedicineRepository(db).findById(medicineId);
        if (med == null || med.userId != user.id) throw new AppException.NotFound("Medicine not found");
        if (!med.isActive) throw new AppException.Validation("Cannot record a dose for an archived medicine");

        BigDecimal qty = quantity;
        String u = unit == null || unit.trim().isEmpty() ? null : unit.trim();
        if (qty == null) {
            if (med.doseAmount == null)
                throw new AppException.Validation("quantity is required (no default dose configured on medicine)");
            qty = med.doseAmount;
        }
        if (qty.signum() <= 0) throw new AppException.Validation("quantity must be positive");
        if (u == null) u = med.doseUnit;
        if (u == null) throw new AppException.Validation("unit is required when quantity is provided");

        long takenAt = takenAtMs != null ? takenAtMs : System.currentTimeMillis();
        List<ConstraintViolation> violations = checkConstraints(user, med, qty, takenAt, null);
        SQLiteDatabase w = db.writable();
        w.beginTransaction();
        try {
            if (!violations.isEmpty()) {
                if (!force) raiseOnBlocking(violations);
                else audit.record(w, "dose.constraint_overridden", user.id, user.id,
                        "medicine", med.id, json("context", "manual_dose"));
            }
            long now = System.currentTimeMillis();
            ContentValues cv = new ContentValues();
            cv.put("medicine_id", med.id);
            cv.putNull("schedule_id");
            cv.putNull("schedule_time_id");
            cv.put("user_id", user.id);
            cv.put("scheduled_at", takenAt);
            cv.put("status", DoseStatus.TAKEN.code);
            cv.put("actual_taken_at", takenAt);
            cv.put("quantity_consumed", qty.toPlainString());
            cv.put("quantity_consumed_unit", u);
            cv.put("notes", notes == null || notes.trim().isEmpty() ? null : notes.trim());
            cv.put("is_manual", 1);
            cv.put("created_at", now);
            cv.put("updated_at", now);
            long doseId = w.insertOrThrow("dose_events", null, cv);
            DoseEvent dose = new DoseEvent();
            dose.id = doseId; dose.medicineId = med.id; dose.userId = user.id;
            inventory.consumeForDose(w, dose, qty, u);
            audit.record(w, "dose.manual_recorded", user.id, user.id, "dose_event", doseId,
                    json("medicine_id", med.id, "quantity", qty.toPlainString(),
                            "unit", u, "forced", force));
            w.setTransactionSuccessful();
        } finally { w.endTransaction(); }
        return findById(user.id, lastInsertedDoseId());
    }

    private long lastInsertedDoseId() {
        try (Cursor c = db.readable().rawQuery("SELECT last_insert_rowid()", null)) {
            return c.moveToFirst() ? c.getLong(0) : 0;
        }
    }

    // ------------------------------------------------------------- adherence

    public Map<String, Object> computeAdherence(long userId, long startMs, long endMs) {
        Map<DoseStatus, Integer> counts = new HashMap<>();
        try (Cursor c = db.readable().rawQuery(
                "SELECT status, COUNT(*) FROM dose_events WHERE user_id=? AND scheduled_at>=? " +
                "AND scheduled_at<? AND status IN ('taken','forgotten','skipped') GROUP BY status",
                new String[]{String.valueOf(userId), String.valueOf(startMs), String.valueOf(endMs)})) {
            while (c.moveToNext()) counts.put(DoseStatus.fromCode(c.getString(0)), c.getInt(1));
        }
        int taken = counts.getOrDefault(DoseStatus.TAKEN, 0);
        int forgotten = counts.getOrDefault(DoseStatus.FORGOTTEN, 0);
        int skipped = counts.getOrDefault(DoseStatus.SKIPPED, 0);
        int denom = taken + forgotten + skipped;
        Map<String, Object> out = new HashMap<>();
        out.put("taken", taken);
        out.put("forgotten", forgotten);
        out.put("skipped", skipped);
        out.put("total_acted", denom);
        out.put("adherence", denom > 0 ? (double) taken / denom : null);
        return out;
    }

    // ---------------------------------------------------------------- helpers

    private static final class Resolved { BigDecimal qty; String unit; }

    private Resolved resolveQuantityAndUnit(SQLiteDatabase w, DoseEvent dose, Medicine med) {
        Resolved r = new Resolved();
        if (dose.scheduleTimeId != null) {
            try (Cursor c = w.query("schedule_times", null, "id=?",
                    new String[]{String.valueOf(dose.scheduleTimeId)}, null, null, null)) {
                if (c.moveToFirst()) {
                    ScheduleTime t = new ScheduleTime();
                    t.doseAmount = CursorUtils.getDecimal(c, "dose_amount");
                    t.doseUnit = CursorUtils.getString(c, "dose_unit");
                    if (t.doseAmount != null) { r.qty = t.doseAmount; r.unit = t.doseUnit; }
                }
            }
        }
        if (r.qty == null && med != null && med.doseAmount != null) {
            r.qty = med.doseAmount;
            if (r.unit == null) r.unit = med.doseUnit;
        }
        if (r.qty == null) {
            int hasInv = scalar("SELECT 1 FROM inventory WHERE medicine_id=? LIMIT 1",
                    new String[]{String.valueOf(dose.medicineId)});
            if (hasInv > 0)
                throw new AppException.Validation(
                        "Quantity is required because inventory is tracked for this medicine.");
            return r;
        }
        if (r.unit == null && med != null) r.unit = med.doseUnit;
        if (r.unit == null) throw new AppException.Validation("unit is required when quantity is provided");
        return r;
    }

    private DoseEvent lockDose(SQLiteDatabase w, long userId, long doseId) {
        try (Cursor c = w.query("dose_events", null, "id=? AND user_id=?",
                new String[]{String.valueOf(doseId), String.valueOf(userId)}, null, null, null)) {
            if (!c.moveToFirst()) throw new AppException.NotFound("Dose not found");
            return map(c);
        }
    }

    private BigDecimal sumTakenQuantity(long userId, long medicineId, long start, long end, Long exclude) {
        String sql = "SELECT quantity_consumed FROM dose_events WHERE user_id=? AND medicine_id=? " +
                "AND status='taken' AND actual_taken_at>=? AND actual_taken_at<?" +
                (exclude != null ? " AND id!=?" : "");
        List<String> args = new ArrayList<>();
        args.add(String.valueOf(userId)); args.add(String.valueOf(medicineId));
        args.add(String.valueOf(start)); args.add(String.valueOf(end));
        if (exclude != null) args.add(String.valueOf(exclude));
        BigDecimal sum = BigDecimal.ZERO;
        try (Cursor c = db.readable().rawQuery(sql, args.toArray(new String[0]))) {
            while (c.moveToNext()) {
                String s = c.getString(0);
                if (s != null) sum = sum.add(new BigDecimal(s));
            }
        }
        return sum;
    }

    private Long lastTakenBefore(long userId, long medicineId, long beforeMs, Long exclude) {
        String sql = "SELECT actual_taken_at FROM dose_events WHERE user_id=? AND medicine_id=? " +
                "AND status='taken' AND actual_taken_at IS NOT NULL AND actual_taken_at<?" +
                (exclude != null ? " AND id!=?" : "") + " ORDER BY actual_taken_at DESC LIMIT 1";
        List<String> args = new ArrayList<>();
        args.add(String.valueOf(userId)); args.add(String.valueOf(medicineId)); args.add(String.valueOf(beforeMs));
        if (exclude != null) args.add(String.valueOf(exclude));
        try (Cursor c = db.readable().rawQuery(sql, args.toArray(new String[0]))) {
            return c.moveToFirst() ? c.getLong(0) : null;
        }
    }

    private int scalar(String sql, String[] args) {
        try (Cursor c = db.readable().rawQuery(sql, args)) { return c.moveToNext() ? 1 : 0; }
    }

    private static long todayStartUtc(ZoneId tz, LocalDate d) {
        return d.atStartOfDay(tz).toInstant().toEpochMilli();
    }

    private static ZoneId zone(User user) {
        try { return ZoneId.of(user.timezone == null ? "UTC" : user.timezone); }
        catch (Exception e) { return ZoneId.of("UTC"); }
    }

    private String snapshot(DoseEvent d) {
        return json("status", d.status.code,
                "actual_taken_at", d.actualTakenAt, "quantity_consumed",
                d.quantityConsumed == null ? null : d.quantityConsumed.toPlainString());
    }

    private String snapshotReloaded(SQLiteDatabase w, long doseId) {
        try (Cursor c = w.query("dose_events", null, "id=?",
                new String[]{String.valueOf(doseId)}, null, null, null)) {
            if (c.moveToFirst()) return snapshot(map(c));
        }
        return "{}";
    }

    /** Tiny JSON builder for audit metadata (Android's org.json). */
    private String json(Object... kv) {
        JSONObject o = new JSONObject();
        for (int i = 0; i + 1 < kv.length; i += 2) {
            try { o.put(String.valueOf(kv[i]), kv[i + 1]); } catch (Exception ignore) {}
        }
        return o.toString();
    }

    private DoseEvent map(Cursor c) {
        DoseEvent d = new DoseEvent();
        d.id = c.getLong(c.getColumnIndexOrThrow("id"));
        d.medicineId = c.getLong(c.getColumnIndexOrThrow("medicine_id"));
        d.scheduleId = CursorUtils.getLong(c, "schedule_id");
        d.scheduleTimeId = CursorUtils.getLong(c, "schedule_time_id");
        d.userId = c.getLong(c.getColumnIndexOrThrow("user_id"));
        d.scheduledAt = c.getLong(c.getColumnIndexOrThrow("scheduled_at"));
        d.status = DoseStatus.fromCode(CursorUtils.getString(c, "status"));
        d.actualTakenAt = CursorUtils.getLong(c, "actual_taken_at");
        d.markedForgottenAt = CursorUtils.getLong(c, "marked_forgotten_at");
        d.markedSkippedAt = CursorUtils.getLong(c, "marked_skipped_at");
        d.quantityConsumed = CursorUtils.getDecimal(c, "quantity_consumed");
        d.quantityConsumedUnit = CursorUtils.getString(c, "quantity_consumed_unit");
        d.notes = CursorUtils.getString(c, "notes");
        d.isManual = CursorUtils.getBool(c, "is_manual");
        d.createdAt = c.getLong(c.getColumnIndexOrThrow("created_at"));
        d.updatedAt = c.getLong(c.getColumnIndexOrThrow("updated_at"));
        if (CursorUtils.hasCol(c, "medicine_name")) d.medicineName = CursorUtils.getString(c, "medicine_name");
        return d;
    }
}
