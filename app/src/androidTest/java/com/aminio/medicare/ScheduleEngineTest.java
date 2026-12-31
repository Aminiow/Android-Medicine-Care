package com.aminio.medicare;

import static org.junit.Assert.assertTrue;

import android.content.Context;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import com.aminio.medicare.data.Database;
import com.aminio.medicare.data.MedicineRepository;
import com.aminio.medicare.data.ScheduleRepository;
import com.aminio.medicare.data.UserRepository;
import com.aminio.medicare.domain.ScheduleEngine;
import com.aminio.medicare.model.Enums.MedicineCategory;
import com.aminio.medicare.model.Enums.ScheduleType;
import com.aminio.medicare.model.Enums.UserRole;
import com.aminio.medicare.model.Medicine;
import com.aminio.medicare.model.Schedule;
import com.aminio.medicare.model.ScheduleTime;
import com.aminio.medicare.model.User;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;

/**
 * Regression test for the schedule-save crash: generating doses for a newly created
 * schedule must not violate the dose_events.schedule_time_id foreign key. Verifies the
 * fix where ScheduleRepository.insert writes the generated time-row ids back onto the
 * in-memory ScheduleTime objects before the engine inserts doses.
 */
@RunWith(AndroidJUnit4.class)
public class ScheduleEngineTest {

    private Database db;
    private long userId;

    @Before
    public void setUp() {
        Context ctx = InstrumentationRegistry.getInstrumentation().getTargetContext();
        db = Database.init(ctx);
        db.writable().delete("dose_events", null, null);
        db.writable().delete("schedule_times", null, null);
        db.writable().delete("schedule_days", null, null);
        db.writable().delete("schedules", null, null);
        db.writable().delete("inventory", null, null);
        db.writable().delete("medicines", null, null);
        UserRepository ur = new UserRepository(db);
        User u = ur.findByUsername("schedtest");
        if (u == null) {
            u = new User();
            u.firstName = "Sched"; u.lastName = "Test"; u.username = "schedtest";
            u.role = UserRole.OWNER; u.passwordHash = "x";
            userId = ur.insert(u);
        } else userId = u.id;
    }

    @Test
    public void generateDosesForNewSchedule_noForeignKeyCrash() {
        MedicineRepository mr = new MedicineRepository(db);
        Medicine m = new Medicine();
        m.userId = userId; m.name = "SchedMed"; m.category = MedicineCategory.TABLET;
        m.doseAmount = new BigDecimal("1"); m.doseUnit = "tablet";
        long medId = mr.insert(m);

        Schedule s = new Schedule();
        s.medicineId = medId; s.userId = userId; s.scheduleType = ScheduleType.DAILY;
        s.startDate = LocalDate.now(); s.timezone = ZoneId.systemDefault().getId(); s.isActive = true;
        ScheduleTime t = new ScheduleTime();
        t.scheduledTime = LocalTime.of(9, 30);
        t.doseAmount = new BigDecimal("1"); t.doseUnit = "tablet";
        s.times.add(t);

        ScheduleRepository sr = new ScheduleRepository(db);
        long sid = sr.insert(s);
        assertTrue("schedule inserted", sid > 0);
        assertTrue("time id populated after insert (fix)", s.times.get(0).id > 0);

        ScheduleEngine engine = new ScheduleEngine(db);
        Medicine fresh = mr.findById(medId);
        int created = engine.generateForSchedule(s, fresh, 14, System.currentTimeMillis());

        assertTrue("doses generated without FK violation", created > 0);
        try (android.database.Cursor c = db.readable().rawQuery(
                "SELECT COUNT(*) FROM dose_events WHERE schedule_id=?", new String[]{String.valueOf(sid)})) {
            c.moveToFirst();
            assertTrue("dose rows persisted", c.getInt(0) > 0);
        }
        // schedule_time_id must reference a real row
        try (android.database.Cursor c = db.readable().rawQuery(
                "SELECT schedule_time_id FROM dose_events WHERE schedule_id=? LIMIT 1",
                new String[]{String.valueOf(sid)})) {
            c.moveToFirst();
            long stId = c.getLong(0);
            try (android.database.Cursor v = db.readable().rawQuery(
                    "SELECT 1 FROM schedule_times WHERE id=?", new String[]{String.valueOf(stId)})) {
                assertTrue("dose references an existing schedule_time", v.moveToFirst());
            }
        }
    }
}
