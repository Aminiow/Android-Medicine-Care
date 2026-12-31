package com.aminio.medicare;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import android.content.Context;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import com.aminio.medicare.data.Database;
import com.aminio.medicare.data.DoseRepository;
import com.aminio.medicare.data.InventoryRepository;
import com.aminio.medicare.data.MedicineRepository;
import com.aminio.medicare.data.UserRepository;
import com.aminio.medicare.model.DoseEvent;
import com.aminio.medicare.model.Enums.DoseStatus;
import com.aminio.medicare.model.Enums.MedicineCategory;
import com.aminio.medicare.model.Enums.UserRole;
import com.aminio.medicare.model.Inventory;
import com.aminio.medicare.model.Medicine;
import com.aminio.medicare.model.User;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.math.BigDecimal;

/**
 * On-device integration tests for the SQLite schema, repositories and the
 * dose→inventory integrity rules. Requires a connected device or emulator
 * (skipped in headless CI). Run with: ./gradlew connectedDebugAndroidTest
 */
@RunWith(AndroidJUnit4.class)
public class RepositoryIntegrationTest {

    private Database db;
    private User user;

    @Before
    public void setUp() {
        Context ctx = InstrumentationRegistry.getInstrumentation().getTargetContext();
        db = Database.init(ctx);
        db.writable().delete("dose_events", null, null);
        db.writable().delete("inventory_transactions", null, null);
        db.writable().delete("inventory", null, null);
        db.writable().delete("medicines", null, null);
        UserRepository ur = new UserRepository(db);
        user = ur.findByUsername("ittest");
        if (user == null) {
            User u = new User();
            u.firstName = "IT";
            u.lastName = "Test";
            u.username = "ittest";
            u.role = UserRole.OWNER;
            u.passwordHash = "x";
            long id = ur.insert(u);
            user = ur.findById(id);
        }
    }

    @Test
    public void medicineCrudRoundTrips() {
        MedicineRepository mr = new MedicineRepository(db);
        Medicine m = new Medicine();
        m.userId = user.id;
        m.name = "Ibuprofen";
        m.category = MedicineCategory.TABLET;
        m.doseAmount = new BigDecimal("200");
        m.doseUnit = "mg";
        long id = mr.insert(m);
        Medicine loaded = mr.findById(id);
        assertNotNull(loaded);
        assertEquals("Ibuprofen", loaded.name);
        assertEquals(new BigDecimal("200"), loaded.doseAmount);
    }

    @Test
    public void markTakenConsumesInventoryOnce() {
        MedicineRepository mr = new MedicineRepository(db);
        Medicine m = new Medicine();
        m.userId = user.id;
        m.name = "Stock Med";
        m.doseAmount = new BigDecimal("1");
        m.doseUnit = "tablet";
        long medId = mr.insert(m);

        InventoryRepository ir = new InventoryRepository(db);
        ir.createInventoryForMedicine(user.id, medId, new BigDecimal("10"), "tablet",
                new BigDecimal("2"), com.aminio.medicare.model.Enums.InventoryType.COUNTABLE);

        // Create an upcoming dose directly.
        DoseEvent dose = new DoseEvent();
        dose.medicineId = medId;
        dose.userId = user.id;
        dose.scheduledAt = System.currentTimeMillis();
        android.content.ContentValues cv = new android.content.ContentValues();
        cv.put("medicine_id", medId);
        cv.put("user_id", user.id);
        cv.put("scheduled_at", dose.scheduledAt);
        cv.put("status", DoseStatus.UPCOMING.code);
        cv.put("is_manual", 0);
        long now = System.currentTimeMillis();
        cv.put("created_at", now);
        cv.put("updated_at", now);
        long doseId = db.writable().insert("dose_events", null, cv);

        DoseRepository dr = new DoseRepository(db);
        dr.markTaken(user, doseId, new BigDecimal("3"), "tablet", null, false);

        Inventory inv = ir.getForMedicine(user.id, medId);
        assertEquals(new BigDecimal("7"), inv.currentQuantity);

        DoseEvent after = dr.findById(user.id, doseId);
        assertEquals(DoseStatus.TAKEN, after.status);
        assertNotNull(after.actualTakenAt);
    }

    @Test
    public void dailyLimitBlocksWhenExceeded() {
        MedicineRepository mr = new MedicineRepository(db);
        Medicine m = new Medicine();
        m.userId = user.id;
        m.name = "Capped";
        m.doseAmount = new BigDecimal("2");
        m.doseUnit = "mg";
        m.maxDailyAmount = new BigDecimal("3");
        long medId = mr.insert(m);

        DoseEvent dose = new DoseEvent();
        android.content.ContentValues cv = new android.content.ContentValues();
        cv.put("medicine_id", medId);
        cv.put("user_id", user.id);
        cv.put("scheduled_at", System.currentTimeMillis());
        cv.put("status", DoseStatus.UPCOMING.code);
        cv.put("is_manual", 0);
        long now = System.currentTimeMillis();
        cv.put("created_at", now);
        cv.put("updated_at", now);
        long doseId = db.writable().insert("dose_events", null, cv);

        DoseRepository dr = new DoseRepository(db);
        boolean blocked = false;
        // A single dose of 4 exceeds the configured daily max of 3 → must block.
        try {
            dr.markTaken(user, doseId, new BigDecimal("4"), "mg", null, false);
        } catch (com.aminio.medicare.domain.AppException.Conflict e) {
            blocked = true;
        }
        assertTrue("daily limit must block a dose exceeding the cap", blocked);
        // force=true must record it anyway
        dr.markTaken(user, doseId, new BigDecimal("4"), "mg", null, true);
        assertEquals(DoseStatus.TAKEN, dr.findById(user.id, doseId).status);
    }
}
