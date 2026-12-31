package com.aminio.medicare.ui;

import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import com.aminio.medicare.MedicareApp;
import com.aminio.medicare.R;
import com.aminio.medicare.domain.DoseStateMachine;
import com.aminio.medicare.model.DoseEvent;
import com.aminio.medicare.model.Enums.DoseStatus;
import com.aminio.medicare.model.User;
import com.aminio.medicare.ui.widget.DoseActions;
import com.google.android.material.appbar.MaterialToolbar;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

public class DoseDetailActivity extends AppCompatActivity {

    private DoseEvent dose;
    private User user;
    private final SimpleDateFormat dtFmt = new SimpleDateFormat("EEE d MMM, HH:mm", Locale.getDefault());

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_dose_detail);
        user = MedicareApp.get().services().session().current();
        MaterialToolbar tb = findViewById(R.id.toolbar);
        tb.setTitle("Dose");
        tb.setNavigationOnClickListener(v -> finish());

        findViewById(R.id.act_taken).setOnClickListener(v ->
                DoseActions.taken(this, user, dose, this::reload));
        findViewById(R.id.act_skip).setOnClickListener(v ->
                DoseActions.skip(this, user, dose, this::reload));
        findViewById(R.id.act_forget).setOnClickListener(v ->
                DoseActions.forget(this, user, dose, this::reload));
        findViewById(R.id.act_correct).setOnClickListener(v ->
                DoseActions.correct(this, user, dose, this::reload));
        findViewById(R.id.act_cancel).setOnClickListener(v ->
                DoseActions.cancel(this, user, dose, this::reload));
    }

    @Override
    protected void onResume() {
        super.onResume();
        reload();
    }

    private void reload() {
        long id = getIntent().getLongExtra("dose_id", 0);
        if (user == null) { finish(); return; }
        dose = MedicareApp.get().services().doses().findById(user.id, id);
        if (dose == null) { finish(); return; }

        ((TextView) findViewById(R.id.detail_name)).setText(
                dose.medicineName != null ? dose.medicineName : ("Medicine #" + dose.medicineId));
        boolean overdue = DoseStateMachine.isOverdue(dose, System.currentTimeMillis());
        ((TextView) findViewById(R.id.detail_status)).setText("Status: " + label(dose.status, overdue));
        ((TextView) findViewById(R.id.detail_scheduled)).setText(
                "Scheduled: " + dtFmt.format(new Date(dose.scheduledAt)));

        String acted = actedLabel(dose);
        TextView actual = findViewById(R.id.detail_actual);
        if (acted != null) { actual.setText(acted); actual.setVisibility(View.VISIBLE); }
        else actual.setVisibility(View.GONE);

        TextView notes = findViewById(R.id.detail_notes);
        if (dose.notes != null && !dose.notes.isEmpty()) {
            notes.setText("Notes: " + dose.notes); notes.setVisibility(View.VISIBLE);
        } else notes.setVisibility(View.GONE);

        boolean upcoming = dose.status == DoseStatus.UPCOMING;
        findViewById(R.id.act_taken).setVisibility(upcoming ? View.VISIBLE : View.GONE);
        findViewById(R.id.act_skip).setVisibility(upcoming ? View.VISIBLE : View.GONE);
        findViewById(R.id.act_forget).setVisibility(upcoming ? View.VISIBLE : View.GONE);
        findViewById(R.id.act_correct).setVisibility(dose.isActed() ? View.VISIBLE : View.GONE);
        findViewById(R.id.act_cancel).setVisibility(upcoming ? View.VISIBLE : View.GONE);
    }

    private String actedLabel(DoseEvent d) {
        if (d.actualTakenAt != null) return "Taken at: " + dtFmt.format(new Date(d.actualTakenAt))
                + (d.quantityConsumed != null ? "  ·  " + d.quantityConsumed.toPlainString()
                + " " + (d.quantityConsumedUnit == null ? "" : d.quantityConsumedUnit) : "");
        if (d.markedForgottenAt != null) return "Marked forgotten: " + dtFmt.format(new Date(d.markedForgottenAt));
        if (d.markedSkippedAt != null) return "Marked skipped: " + dtFmt.format(new Date(d.markedSkippedAt));
        return null;
    }

    private static String label(DoseStatus s, boolean overdue) {
        if (s == DoseStatus.UPCOMING && overdue) return "Overdue";
        return s.name().charAt(0) + s.name().substring(1).toLowerCase(Locale.ROOT);
    }
}
