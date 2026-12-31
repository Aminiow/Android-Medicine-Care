package com.aminio.medicare.ui;

import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import com.aminio.medicare.MedicareApp;
import com.aminio.medicare.R;
import com.aminio.medicare.model.Inventory;
import com.aminio.medicare.model.Medicine;
import com.aminio.medicare.model.Schedule;
import com.aminio.medicare.model.User;
import com.aminio.medicare.ui.widget.DoseActions;
import com.google.android.material.appbar.MaterialToolbar;

import java.util.List;

public class MedicineDetailActivity extends AppCompatActivity {

    private long medicineId;
    private User user;
    private Medicine medicine;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_medicine_detail);
        user = MedicareApp.get().services().session().current();
        medicineId = getIntent().getLongExtra("medicine_id", 0);

        MaterialToolbar tb = findViewById(R.id.toolbar);
        tb.setNavigationOnClickListener(v -> finish());
        tb.setOnMenuItemClickListener(mi -> {
            int id = mi.getItemId();
            if (id == R.id.action_edit) {
                startActivity(new Intent(this, MedicineEditActivity.class)
                        .putExtra("medicine_id", medicineId));
                return true;
            }
            if (id == R.id.action_archive) { archive(); return true; }
            if (id == R.id.action_pause) { togglePause(); return true; }
            return false;
        });

        findViewById(R.id.md_record_extra).setOnClickListener(v ->
                DoseActions.recordExtra(this, user, medicineId,
                        medicine == null ? "medicine" : medicine.name, this::reload));
        findViewById(R.id.md_add_schedule).setOnClickListener(v ->
                startActivity(new Intent(this, ScheduleEditActivity.class)
                        .putExtra("medicine_id", medicineId)));
        findViewById(R.id.md_adjust).setOnClickListener(v ->
                startActivity(new Intent(this, InventoryDetailActivity.class)
                        .putExtra("medicine_id", medicineId)));
    }

    @Override
    protected void onResume() {
        super.onResume();
        reload();
    }

    private void reload() {
        if (user == null) {
            user = MedicareApp.get().services().session().current();
            if (user == null) { finish(); return; }
        }
        medicine = MedicareApp.get().services().medicines().findById(medicineId);
        if (medicine == null) { finish(); return; }

        ((TextView) findViewById(R.id.md_name)).setText(medicine.name);
        StringBuilder sb = new StringBuilder(capitalise(medicine.category.code));
        if (medicine.doseAmount != null) sb.append(" · ").append(medicine.doseAmount.toPlainString())
                .append(" ").append(medicine.doseUnit == null ? "" : medicine.doseUnit);
        if (medicine.maxDailyAmount != null) sb.append("\nMax/day: ").append(medicine.maxDailyAmount.toPlainString());
        if (medicine.minIntervalMinutes != null) sb.append(" · Min interval: ").append(medicine.minIntervalMinutes).append(" min");
        ((TextView) findViewById(R.id.md_summary)).setText(sb);

        Inventory inv = MedicareApp.get().services().inventory().getForMedicine(user.id, medicineId);
        TextView invText = findViewById(R.id.md_inventory);
        findViewById(R.id.md_adjust).setVisibility(inv == null ? View.GONE : View.VISIBLE);
        if (inv == null) invText.setText("Not tracked");
        else invText.setText(inv.currentQuantity.toPlainString() + " " + inv.unit
                + (inv.isLow() ? "  ·  Low stock" : "")
                + (inv.lowStockThreshold != null ? "  (alert ≤ " + inv.lowStockThreshold.toPlainString() + ")" : ""));

        renderSchedules();
    }

    private void renderSchedules() {
        LinearLayout container = findViewById(R.id.md_schedule_container);
        container.removeAllViews();
        List<Schedule> schedules = MedicareApp.get().services().schedules().listForMedicine(medicineId);
        if (schedules.isEmpty()) {
            TextView empty = new TextView(this);
            empty.setText("No schedules yet. Add one to generate doses.");
            empty.setTextAppearance(R.style.Text_Caption);
            empty.setPadding(0, 8, 0, 0);
            container.addView(empty);
            return;
        }
        LayoutInflater inflater = LayoutInflater.from(this);
        for (Schedule s : schedules) {
            View row = inflater.inflate(R.layout.item_schedule, container, false);
            ((TextView) row.findViewById(R.id.sched_summary)).setText(describe(s));
            ((TextView) row.findViewById(R.id.sched_meta)).setText(
                    (s.isActive ? "Active" : "Inactive") + " · " + s.timezone);
            row.findViewById(R.id.sched_edit).setOnClickListener(v ->
                    startActivity(new Intent(this, ScheduleEditActivity.class)
                            .putExtra("schedule_id", s.id)
                            .putExtra("medicine_id", medicineId)));
            row.findViewById(R.id.sched_delete).setOnClickListener(v -> deleteSchedule(s));
            container.addView(row);
        }
    }

    private String describe(Schedule s) {
        StringBuilder times = new StringBuilder();
        for (com.aminio.medicare.model.ScheduleTime t : s.times) {
            if (times.length() > 0) times.append(", ");
            times.append(t.scheduledTime);
        }
        switch (s.scheduleType) {
            case INTERVAL: return "Every " + s.intervalHours + "h from " + s.startDate;
            case WEEKDAYS: return "Weekdays " + s.weekdays + " at " + times;
            default: return "Daily at " + times;
        }
    }

    private void deleteSchedule(Schedule s) {
        new AlertDialog.Builder(this)
                .setTitle("Delete schedule")
                .setMessage("This cancels its future doses. Past doses are kept.")
                .setPositiveButton(R.string.action_delete, (d, w) -> {
                    MedicareApp.get().services().engine().cancelFutureDoses(s.id, System.currentTimeMillis());
                    MedicareApp.get().services().schedules().delete(s.id);
                    reload();
                })
                .setNegativeButton(R.string.action_cancel, null)
                .show();
    }

    private void togglePause() {
        MedicareApp.get().services().medicines().setPaused(medicineId, !medicine.isPaused);
        if (medicine.isPaused) {
            // resume: regenerate upcoming doses
            List<Schedule> ss = MedicareApp.get().services().schedules().listForMedicine(medicineId);
            Medicine fresh = MedicareApp.get().services().medicines().findById(medicineId);
            for (Schedule s : ss) MedicareApp.get().services().engine().generateForSchedule(s, fresh);
        } else {
            for (Schedule s : MedicareApp.get().services().schedules().listForMedicine(medicineId))
                MedicareApp.get().services().engine().cancelFutureDoses(s.id, System.currentTimeMillis());
        }
        reload();
    }

    private void archive() {
        new AlertDialog.Builder(this)
                .setTitle("Archive medicine")
                .setMessage("Archiving hides it and cancels future doses. History is kept.")
                .setPositiveButton("Archive", (d, w) -> {
                    MedicareApp.get().services().medicines().setActive(medicineId, false);
                    for (Schedule s : MedicareApp.get().services().schedules().listForMedicine(medicineId)) {
                        MedicareApp.get().services().engine().cancelFutureDoses(s.id, System.currentTimeMillis());
                        MedicareApp.get().services().schedules().setActive(s.id, false);
                    }
                    Toast.makeText(this, "Archived", Toast.LENGTH_SHORT).show();
                    finish();
                })
                .setNegativeButton(R.string.action_cancel, null)
                .show();
    }

    private static String capitalise(String s) { return s.isEmpty() ? s : s.substring(0, 1).toUpperCase() + s.substring(1); }
}
