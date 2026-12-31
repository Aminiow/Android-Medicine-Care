package com.aminio.medicare.data;

import android.content.ContentValues;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import com.aminio.medicare.domain.AppException;
import com.aminio.medicare.model.DoseEvent;
import com.aminio.medicare.model.Enums.InventoryTransactionType;
import com.aminio.medicare.model.Enums.InventoryType;
import com.aminio.medicare.model.Inventory;
import com.aminio.medicare.model.InventoryTransaction;
import com.aminio.medicare.model.Medicine;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/**
 * Inventory ledger. {@code inventory.current_quantity} is a cache; the transaction
 * table is the source of truth. Invariant: current = initial + Σ quantity_change.
 *
 * Units are never silently converted. The mutation helpers (consume/reverse/correct)
 * do NOT commit — callers wrap them in a unit of work with the dose change. The
 * standalone actions (create/refill/adjust/delete) manage their own transaction.
 */
public class InventoryRepository {

    private final Database db;

    public InventoryRepository(Database db) { this.db = db; }

    // ---------------------------------------------------------------- queries

    public Inventory getForMedicine(long userId, long medicineId) {
        try (Cursor c = db.readable().query("inventory", null,
                "medicine_id=? AND user_id=?",
                new String[]{String.valueOf(medicineId), String.valueOf(userId)},
                null, null, null)) {
            return c.moveToFirst() ? map(c) : null;
        }
    }

    public List<Inventory> listForUser(long userId) {
        List<Inventory> out = new ArrayList<>();
        try (Cursor c = db.readable().rawQuery(
                "SELECT i.*, m.name AS medicine_name FROM inventory i " +
                "JOIN medicines m ON m.id=i.medicine_id WHERE i.user_id=? ORDER BY i.updated_at DESC",
                new String[]{String.valueOf(userId)})) {
            while (c.moveToNext()) out.add(map(c));
        }
        return out;
    }

    public List<Inventory> listLowStock(long userId) {
        List<Inventory> out = new ArrayList<>();
        String sql = "SELECT i.*, m.name AS medicine_name FROM inventory i " +
                "JOIN medicines m ON m.id=i.medicine_id " +
                "WHERE i.user_id=? AND i.low_stock_threshold IS NOT NULL " +
                "AND CAST(i.current_quantity AS REAL) <= CAST(i.low_stock_threshold AS REAL) " +
                "AND CAST(i.current_quantity AS REAL) > 0 " +
                "ORDER BY CAST(i.current_quantity AS REAL) ASC";
        try (Cursor c = db.readable().rawQuery(sql, new String[]{String.valueOf(userId)})) {
            while (c.moveToNext()) out.add(map(c));
        }
        return out;
    }

    public List<Inventory> listOutOfStock(long userId) {
        List<Inventory> out = new ArrayList<>();
        String sql = "SELECT i.*, m.name AS medicine_name FROM inventory i " +
                "JOIN medicines m ON m.id=i.medicine_id " +
                "WHERE i.user_id=? AND CAST(i.current_quantity AS REAL) <= 0 " +
                "ORDER BY i.updated_at DESC";
        try (Cursor c = db.readable().rawQuery(sql, new String[]{String.valueOf(userId)})) {
            while (c.moveToNext()) out.add(map(c));
        }
        return out;
    }

    /** Net consumed for a dose = -(sum of quantity_change across its transactions). */
    public BigDecimal netConsumedForDose(long doseEventId) {
        try (Cursor c = db.readable().rawQuery(
                "SELECT COALESCE(SUM(CAST(quantity_change AS REAL)),0) FROM inventory_transactions " +
                "WHERE dose_event_id=?", new String[]{String.valueOf(doseEventId)})) {
            if (c.moveToFirst()) {
                // Recompute exactly with BigDecimal from stored strings to avoid float drift.
            }
        }
        BigDecimal sum = BigDecimal.ZERO;
        try (Cursor c = db.readable().rawQuery(
                "SELECT quantity_change FROM inventory_transactions WHERE dose_event_id=?",
                new String[]{String.valueOf(doseEventId)})) {
            while (c.moveToNext()) {
                String s = c.getString(0);
                if (s != null) sum = sum.add(new BigDecimal(s));
            }
        }
        return sum.negate();
    }

    public List<InventoryTransaction> listTransactions(long userId, long medicineId,
                                                       int limit, int offset) {
        Inventory inv = getForMedicine(userId, medicineId);
        if (inv == null) throw new AppException.NotFound("Inventory not found for this medicine");
        List<InventoryTransaction> out = new ArrayList<>();
        try (Cursor c = db.readable().rawQuery(
                "SELECT * FROM inventory_transactions WHERE inventory_id=? " +
                "ORDER BY created_at DESC LIMIT ? OFFSET ?",
                new String[]{String.valueOf(inv.id), String.valueOf(limit), String.valueOf(offset)})) {
            while (c.moveToNext()) out.add(mapTx(c));
        }
        return out;
    }

    // ------------------------------------------------------- create (commits)

    public Inventory createInventoryForMedicine(long userId, long medicineId,
                                                BigDecimal initial, String unit,
                                                BigDecimal threshold, InventoryType type) {
        Medicine med = new MedicineRepository(db).findById(medicineId);
        if (med == null || med.userId != userId) throw new AppException.NotFound("Medicine not found");
        if (getForMedicine(userId, medicineId) != null)
            throw new AppException.Conflict("Inventory is already tracked for this medicine");
        if (initial == null || initial.signum() <= 0)
            throw new AppException.Validation("initial_quantity must be a positive number");
        if (unit == null || unit.trim().isEmpty())
            throw new AppException.Validation("unit is required");
        if (unit.trim().length() > 32)
            throw new AppException.Validation("unit is too long");
        if (med.doseUnit != null && !med.doseUnit.equals(unit.trim()))
            throw new AppException.UnitMismatch(
                    "Medicine dose unit is '" + med.doseUnit + "' but inventory unit is '"
                            + unit.trim() + "'. They must match.");
        if (threshold != null && threshold.signum() < 0)
            throw new AppException.Validation("low_stock_threshold cannot be negative");
        if (type == null) type = InventoryType.COUNTABLE;

        SQLiteDatabase w = db.writable();
        w.beginTransaction();
        try {
            long now = System.currentTimeMillis();
            ContentValues cv = new ContentValues();
            cv.put("medicine_id", medicineId);
            cv.put("user_id", userId);
            cv.put("inventory_type", type.code);
            cv.put("initial_quantity", initial.toPlainString());
            cv.put("current_quantity", initial.toPlainString());
            cv.put("unit", unit.trim());
            cv.put("low_stock_threshold", CursorUtils.fmtDecimal(threshold));
            cv.put("version", 1);
            cv.put("updated_at", now);
            long id = w.insert("inventory", null, cv);

            insertTx(w, id, userId, InventoryTransactionType.INITIAL, initial, initial,
                    unit.trim(), null, "Initial stock", now);
            w.setTransactionSuccessful();
        } finally {
            w.endTransaction();
        }
        return getForMedicine(userId, medicineId);
    }

    // ------------------------------------------- mutations (no commit here)

    /** Consume stock for a dose. Returns null if inventory is not tracked. */
    public InventoryTransaction consumeForDose(SQLiteDatabase w, DoseEvent dose,
                                               BigDecimal quantity, String unit) {
        if (quantity == null || quantity.signum() <= 0)
            throw new AppException.Validation("Consumption quantity must be positive");
        Inventory inv = lockInventory(w, dose.medicineId, dose.userId);
        if (inv == null) return null;
        if (!inv.unit.equals(unit))
            throw new AppException.UnitMismatch(
                    "Inventory is tracked in '" + inv.unit + "' but the dose is in '" + unit
                            + "'. Fix the unit mismatch before recording this dose.");
        if (inv.currentQuantity.compareTo(quantity) < 0)
            throw new AppException.InsufficientStock(
                    "Not enough stock. Have " + inv.currentQuantity.toPlainString() + " " + inv.unit
                            + ", need " + quantity.toPlainString() + ".");
        BigDecimal newBalance = inv.currentQuantity.subtract(quantity);
        long now = System.currentTimeMillis();
        try {
            insertTx(w, inv.id, dose.userId, InventoryTransactionType.DOSE_CONSUMED,
                    quantity.negate(), newBalance, unit, dose.id, "Dose taken", now);
        } catch (android.database.SQLException e) {
            throw new AppException.Conflict(
                    "This dose has already consumed inventory. Use correction to change it.");
        }
        bumpInventory(w, inv.id, newBalance, inv.version + 1, now);
        InventoryTransaction tx = new InventoryTransaction();
        tx.inventoryId = inv.id; tx.quantityChange = quantity.negate();
        tx.balanceAfter = newBalance; tx.unit = unit; tx.doseEventId = dose.id;
        return tx;
    }

    /** Reverse the dose_consumed for this dose (if any). No commit. */
    public void reverseDoseConsumption(SQLiteDatabase w, DoseEvent dose, String reason) {
        InventoryTransaction consumed = findTxByType(w, dose.id, InventoryTransactionType.DOSE_CONSUMED);
        if (consumed == null) return;
        if (netConsumedForDose(dose.id).signum() == 0) return;
        Inventory inv = lockInventoryById(w, consumed.inventoryId);
        BigDecimal amount = consumed.quantityChange.negate();
        BigDecimal newBalance = inv.currentQuantity.add(amount);
        long now = System.currentTimeMillis();
        insertTx(w, inv.id, dose.userId, InventoryTransactionType.REVERSAL,
                amount, newBalance, consumed.unit, dose.id,
                reason == null ? "Dose corrected to a non-taken status" : reason, now);
        bumpInventory(w, inv.id, newBalance, inv.version + 1, now);
    }

    /** Adjust consumed quantity for a dose to newQuantity. No commit. */
    public void correctConsumption(SQLiteDatabase w, DoseEvent dose,
                                   BigDecimal newQuantity, String unit, String reason) {
        if (newQuantity.signum() < 0) throw new AppException.Validation("Quantity cannot be negative");
        Inventory inv = lockInventory(w, dose.medicineId, dose.userId);
        if (inv == null) return;
        if (!inv.unit.equals(unit))
            throw new AppException.UnitMismatch("Inventory is in '" + inv.unit + "' but correction is in '" + unit + "'");
        BigDecimal net = netConsumedForDose(dose.id);
        BigDecimal delta = newQuantity.subtract(net);
        if (delta.signum() == 0) return;
        BigDecimal newBalance = inv.currentQuantity.subtract(delta);
        if (newBalance.signum() < 0)
            throw new AppException.InsufficientStock(
                    "Correction would result in negative stock. Have "
                            + inv.currentQuantity.toPlainString() + " " + inv.unit + ", delta is " + delta.toPlainString() + ".");
        boolean hasConsumed = findTxByType(w, dose.id, InventoryTransactionType.DOSE_CONSUMED) != null;
        InventoryTransactionType type = (!hasConsumed && delta.signum() > 0)
                ? InventoryTransactionType.DOSE_CONSUMED : InventoryTransactionType.CORRECTION;
        long now = System.currentTimeMillis();
        insertTx(w, inv.id, dose.userId, type, delta.negate(), newBalance, unit, dose.id,
                reason == null ? ("Correction: " + net.toPlainString() + " → " + newQuantity.toPlainString()) : reason, now);
        bumpInventory(w, inv.id, newBalance, inv.version + 1, now);
    }

    // --------------------------------------------- standalone actions (commit)

    public void addRefill(long userId, long medicineId, BigDecimal qty, String reason) {
        if (qty == null || qty.signum() <= 0) throw new AppException.Validation("Refill quantity must be positive");
        SQLiteDatabase w = db.writable();
        w.beginTransaction();
        try {
            Inventory inv = lockInventory(w, medicineId, userId);
            if (inv == null) throw new AppException.NotFound("No inventory tracked for this medicine");
            BigDecimal newBalance = inv.currentQuantity.add(qty);
            long now = System.currentTimeMillis();
            insertTx(w, inv.id, userId, InventoryTransactionType.REFILL, qty, newBalance,
                    inv.unit, null, reason == null ? "Refill" : reason, now);
            bumpInventory(w, inv.id, newBalance, inv.version + 1, now);
            w.setTransactionSuccessful();
        } finally { w.endTransaction(); }
    }

    public void adjustStock(long userId, long medicineId, BigDecimal newQty, String reason) {
        if (newQty == null || newQty.signum() < 0) throw new AppException.Validation("Quantity cannot be negative");
        SQLiteDatabase w = db.writable();
        w.beginTransaction();
        try {
            Inventory inv = lockInventory(w, medicineId, userId);
            if (inv == null) throw new AppException.NotFound("No inventory tracked for this medicine");
            BigDecimal delta = newQty.subtract(inv.currentQuantity);
            if (delta.signum() == 0) { w.setTransactionSuccessful(); return; }
            long now = System.currentTimeMillis();
            insertTx(w, inv.id, userId, InventoryTransactionType.MANUAL_ADJUSTMENT, delta, newQty,
                    inv.unit, null,
                    reason == null ? ("Manual adjustment: " + inv.currentQuantity.toPlainString() + " → " + newQty.toPlainString()) : reason, now);
            bumpInventory(w, inv.id, newQty, inv.version + 1, now);
            w.setTransactionSuccessful();
        } finally { w.endTransaction(); }
    }

    public void deleteInventory(long userId, long medicineId) {
        Inventory inv = getForMedicine(userId, medicineId);
        if (inv == null) throw new AppException.NotFound("No inventory tracked for this medicine");
        int consumed = scalarInt("SELECT COUNT(*) FROM inventory_transactions " +
                "WHERE inventory_id=? AND transaction_type='dose_consumed'",
                new String[]{String.valueOf(inv.id)});
        if (consumed > 0)
            throw new AppException.Conflict(
                    "Cannot remove inventory tracking because doses have already consumed from it. " +
                    "Keep the history — adjust stock to 0 instead.");
        db.writable().delete("inventory", "id=?", new String[]{String.valueOf(inv.id)});
    }

    // ---------------------------------------------------------------- internals

    private Inventory lockInventory(SQLiteDatabase w, long medicineId, long userId) {
        // SQLite serialises writes; the surrounding transaction is the "row lock".
        try (Cursor c = w.query("inventory", null, "medicine_id=? AND user_id=?",
                new String[]{String.valueOf(medicineId), String.valueOf(userId)}, null, null, null)) {
            return c.moveToFirst() ? map(c) : null;
        }
    }

    private Inventory lockInventoryById(SQLiteDatabase w, long id) {
        try (Cursor c = w.query("inventory", null, "id=?",
                new String[]{String.valueOf(id)}, null, null, null)) {
            if (!c.moveToFirst()) throw new AppException.NotFound("Inventory row missing");
            return map(c);
        }
    }

    private InventoryTransaction findTxByType(SQLiteDatabase w, long doseEventId,
                                              InventoryTransactionType type) {
        try (Cursor c = w.query("inventory_transactions", null,
                "dose_event_id=? AND transaction_type=?",
                new String[]{String.valueOf(doseEventId), type.code}, null, null, null)) {
            return c.moveToFirst() ? mapTx(c) : null;
        }
    }

    private void insertTx(SQLiteDatabase w, long inventoryId, long userId,
                          InventoryTransactionType type, BigDecimal change, BigDecimal balanceAfter,
                          String unit, Long doseEventId, String reason, long now) {
        ContentValues cv = new ContentValues();
        cv.put("inventory_id", inventoryId);
        cv.put("user_id", userId);
        cv.put("transaction_type", type.code);
        cv.put("quantity_change", change.toPlainString());
        cv.put("balance_after", balanceAfter.toPlainString());
        cv.put("unit", unit);
        if (doseEventId == null) cv.putNull("dose_event_id"); else cv.put("dose_event_id", doseEventId);
        cv.put("reason", reason);
        cv.put("created_at", now);
        w.insertOrThrow("inventory_transactions", null, cv);
    }

    private void bumpInventory(SQLiteDatabase w, long id, BigDecimal current, int version, long now) {
        ContentValues cv = new ContentValues();
        cv.put("current_quantity", current.toPlainString());
        cv.put("version", version);
        cv.put("updated_at", now);
        w.update("inventory", cv, "id=?", new String[]{String.valueOf(id)});
    }

    private int scalarInt(String sql, String[] args) {
        try (Cursor c = db.readable().rawQuery(sql, args)) {
            return c.moveToFirst() ? c.getInt(0) : 0;
        }
    }

    private Inventory map(Cursor c) {
        Inventory v = new Inventory();
        v.id = c.getLong(c.getColumnIndexOrThrow("id"));
        v.medicineId = c.getLong(c.getColumnIndexOrThrow("medicine_id"));
        v.userId = c.getLong(c.getColumnIndexOrThrow("user_id"));
        v.inventoryType = InventoryType.fromCode(CursorUtils.getString(c, "inventory_type"));
        v.initialQuantity = CursorUtils.getDecimal(c, "initial_quantity");
        v.currentQuantity = CursorUtils.getDecimal(c, "current_quantity");
        v.unit = CursorUtils.getString(c, "unit");
        v.lowStockThreshold = CursorUtils.getDecimal(c, "low_stock_threshold");
        v.version = c.getInt(c.getColumnIndexOrThrow("version"));
        v.updatedAt = c.getLong(c.getColumnIndexOrThrow("updated_at"));
        if (CursorUtils.hasCol(c, "medicine_name")) v.medicineName = CursorUtils.getString(c, "medicine_name");
        return v;
    }

    private InventoryTransaction mapTx(Cursor c) {
        InventoryTransaction t = new InventoryTransaction();
        t.id = c.getLong(c.getColumnIndexOrThrow("id"));
        t.inventoryId = c.getLong(c.getColumnIndexOrThrow("inventory_id"));
        t.userId = c.getLong(c.getColumnIndexOrThrow("user_id"));
        t.transactionType = InventoryTransactionType.fromCode(CursorUtils.getString(c, "transaction_type"));
        t.quantityChange = CursorUtils.getDecimal(c, "quantity_change");
        t.balanceAfter = CursorUtils.getDecimal(c, "balance_after");
        t.unit = CursorUtils.getString(c, "unit");
        t.doseEventId = CursorUtils.getLong(c, "dose_event_id");
        t.reason = CursorUtils.getString(c, "reason");
        t.createdAt = c.getLong(c.getColumnIndexOrThrow("created_at"));
        return t;
    }
}
