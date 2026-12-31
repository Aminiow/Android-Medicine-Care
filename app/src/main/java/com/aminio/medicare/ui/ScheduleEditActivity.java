package com.aminio.medicare.ui;

import android.app.DatePickerDialog;
import android.app.TimePickerDialog;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.aminio.medicare.MedicareApp;
import com.aminio.medicare.R;
import com.aminio.medicare.data.CursorUtils;
import com.aminio.medicare.model.Enums.ScheduleType;
import com.aminio.medicare.model.Medicine;
import com.aminio.medicare.model.Schedule;
import com.aminio.medicare.model.ScheduleTime;
import com.aminio.medicare.model.User;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.textfield.MaterialAutoCompleteTextView;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

public class ScheduleEditActivity extends AppCompatActivity {

    private static final String[] TYPE_LABELS = {"Daily", "Weekdays", "Interval"};
    private static final ScheduleType[] TYPE_VALUES = {
            ScheduleType.DAILY, ScheduleType.WEEKDAYS, ScheduleType.INTERVAL};

    private User user;
    private long medicineId;
    private Schedule existing;

    private ScheduleType type = ScheduleType.DAILY;
    private LocalDate startDate = LocalDate.now();
    private LocalDate endDate = null;
    private final List<LocalTime> times = new ArrayList<>();
    private final List<Integer> weekdays = new ArrayList<>();

    private Button startBtn, endBtn;
    private LinearLayout timesContainer;
    private View intervalWrap, weekdaysWrap;
    private com.google.android.material.textfield.TextInputEditText intervalField;
    private final Button[] wdButtons = new Button[7];

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_schedule_edit);
        user = MedicareApp.get().services().session().current();
        medicineId = getIntent().getLongExtra("medicine_id", 0);
        long scheduleId = getIntent().getLongExtra("schedule_id", 0);
        if (scheduleId > 0) existing = MedicareApp.get().services().schedules().findById(scheduleId);

        MaterialToolbar tb = findViewById(R.id.toolbar);
        tb.setTitle(existing == null ? getString(R.string.section_add_schedule) : "Edit schedule");
        tb.setNavigationOnClickListener(v -> finish());
        tb.setOnMenuItemClickListener(mi -> {
            if (mi.getItemId() == R.id.action_save) { save(); return true; }
            return false;
        });

        startBtn = findViewById(R.id.s_start);
        endBtn = findViewById(R.id.s_end);
        timesContainer = findViewById(R.id.s_times_container);
        intervalWrap = findViewById(R.id.s_interval_wrap);
        weekdaysWrap = findViewById(R.id.s_weekdays_wrap);
        intervalField = findViewById(R.id.s_interval);
        int[] wdIds = {R.id.wd_0, R.id.wd_1, R.id.wd_2, R.id.wd_3, R.id.wd_4, R.id.wd_5, R.id.wd_6};
        for (int i = 0; i < 7; i++) {
            wdButtons[i] = findViewById(wdIds[i]);
            final int idx = i;
            wdButtons[i].setOnClickListener(v -> toggleWeekday(idx));
        }

        MaterialAutoCompleteTextView typeField = findViewById(R.id.s_type);
        typeField.setAdapter(new android.widget.ArrayAdapter<>(this,
                android.R.layout.simple_list_item_1, TYPE_LABELS));
        typeField.setText(TYPE_LABELS[0], false);
        typeField.setOnItemClickListener((p, v, pos, id) -> {
            type = TYPE_VALUES[pos];
            updateVisibility();
        });

        findViewById(R.id.s_add_time).setOnClickListener(v -> pickTime());
        findViewById(R.id.s_save).setOnClickListener(v -> save());

        startBtn.setOnClickListener(v -> pickDate(true));
        endBtn.setOnClickListener(v -> pickDate(false));

        if (existing != null) prefill(typeField);
        updateStartEnd();
        updateVisibility();
    }

    private void prefill(MaterialAutoCompleteTextView typeField) {
        startDate = existing.startDate;
        endDate = existing.endDate;
        type = existing.scheduleType;
        for (int i = 0; i < TYPE_VALUES.length; i++) if (TYPE_VALUES[i] == type) typeField.setText(TYPE_LABELS[i], false);
        times.clear();
        for (ScheduleTime t : existing.times) times.add(t.scheduledTime);
        weekdays.addAll(existing.weekdays);
        if (existing.intervalHours != null) intervalField.setText(String.valueOf(existing.intervalHours));
        for (int wd : weekdays) wdButtons[wd].setSelected(true);
        renderTimes();
    }

    private void updateVisibility() {
        intervalWrap.setVisibility(type == ScheduleType.INTERVAL ? View.VISIBLE : View.GONE);
        weekdaysWrap.setVisibility(type == ScheduleType.WEEKDAYS ? View.VISIBLE : View.GONE);
        timesContainer.setVisibility(type == ScheduleType.INTERVAL ? View.GONE : View.VISIBLE);
        findViewById(R.id.s_add_time).setVisibility(type == ScheduleType.INTERVAL ? View.GONE : View.VISIBLE);
    }

    private void updateStartEnd() {
        startBtn.setText("Start: " + startDate);
        endBtn.setText("End: " + (endDate == null ? "none" : endDate));
    }

    private void pickDate(boolean start) {
        LocalDate base = start ? startDate : (endDate != null ? endDate : LocalDate.now());
        new DatePickerDialog(this, (d, y, m, day) -> {
            LocalDate picked = LocalDate.of(y, m + 1, day);
            if (start) startDate = picked; else endDate = picked;
            updateStartEnd();
        }, base.getYear(), base.getMonthValue() - 1, base.getDayOfMonth()).show();
    }

    private void pickTime() {
        LocalTime now = LocalTime.now();
        new TimePickerDialog(this, (t, h, min) -> {
            LocalTime picked = LocalTime.of(h, min);
            if (!times.contains(picked)) { times.add(picked); times.sort(LocalTime::compareTo); renderTimes(); }
        }, now.getHour(), now.getMinute(), true).show();
    }

    private void toggleWeekday(int idx) {
        if (weekdays.contains(idx)) { weekdays.remove((Integer) idx); wdButtons[idx].setSelected(false); }
        else { weekdays.add(idx); wdButtons[idx].setSelected(true); }
    }

    private void renderTimes() {
        timesContainer.removeAllViews();
        LayoutInflater inflater = LayoutInflater.from(this);
        for (LocalTime t : times) {
            View row = inflater.inflate(R.layout.item_time, timesContainer, false);
            ((TextView) row.findViewById(R.id.time_label)).setText(t.format(CursorUtils.HHMM));
            row.findViewById(R.id.time_remove).setOnClickListener(v -> { times.remove(t); renderTimes(); });
            timesContainer.addView(row);
        }
    }

    private void save() {
        if (type != ScheduleType.INTERVAL && times.isEmpty()) {
            toast("Add at least one dose time"); return;
        }
        if (type == ScheduleType.INTERVAL) {
            String iv = intervalField.getText() == null ? "" : intervalField.getText().toString().trim();
            if (iv.isEmpty() || Integer.parseInt(iv) <= 0) { toast("Interval must be > 0"); return; }
        }
        if (type == ScheduleType.WEEKDAYS && weekdays.isEmpty()) {
            toast("Select at least one weekday"); return;
        }

        Medicine med = MedicareApp.get().services().medicines().findById(medicineId);
        Schedule s = existing != null ? existing : new Schedule();
        s.medicineId = medicineId;
        s.userId = user.id;
        s.scheduleType = type;
        s.startDate = startDate;
        s.endDate = endDate;
        s.timezone = user.timezone;
        s.isActive = true;
        s.intervalHours = type == ScheduleType.INTERVAL
                ? Integer.parseInt(intervalField.getText().toString().trim()) : null;
        s.weekdays = new ArrayList<>(weekdays);
        s.times = new ArrayList<>();
        for (LocalTime t : times) {
            ScheduleTime st = new ScheduleTime();
            st.scheduledTime = t;
            st.doseAmount = med != null ? med.doseAmount : null;
            st.doseUnit = med != null ? med.doseUnit : null;
            s.times.add(st);
        }

        String tz = java.time.ZoneId.systemDefault().getId();
        if (existing == null) {
            long id = MedicareApp.get().services().schedules().insert(s);
            s.id = id;
        } else {
            MedicareApp.get().services().schedules().update(s, null, null, user.id, "Edited");
        }
        // Generate doses for the new/updated window.
        Medicine fresh = MedicareApp.get().services().medicines().findById(medicineId);
        int created = MedicareApp.get().services().engine().regenerateUpcoming(s, fresh,
                com.aminio.medicare.domain.ScheduleEngine.DEFAULT_DAYS_AHEAD, System.currentTimeMillis());
        toast("Saved · " + created + " dose(s) scheduled");
        scheduleReminders(s);
        finish();
    }

    private void scheduleReminders(Schedule s) {
        com.aminio.medicare.notif.Reminders.scheduleForUser(this, user.id);
    }

    private void toast(String m) { Toast.makeText(this, m, Toast.LENGTH_SHORT).show(); }
}
