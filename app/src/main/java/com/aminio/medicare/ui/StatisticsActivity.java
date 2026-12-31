package com.aminio.medicare.ui;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import com.aminio.medicare.MedicareApp;
import com.aminio.medicare.R;
import com.aminio.medicare.model.DoseEvent;
import com.aminio.medicare.model.Enums.DoseStatus;
import com.aminio.medicare.model.User;
import com.aminio.medicare.ui.widget.BarChartView;
import com.google.android.material.appbar.MaterialToolbar;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;

public class StatisticsActivity extends AppCompatActivity {

    private User user;
    private ZoneId tz;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_statistics);
        user = MedicareApp.get().services().session().current();
        tz = user == null ? ZoneId.systemDefault()
                : safeZone(user.timezone);
        MaterialToolbar tb = findViewById(R.id.toolbar);
        tb.setTitle(R.string.section_statistics);
        tb.setNavigationOnClickListener(v -> finish());

        compute();
    }

    private void compute() {
        long now = System.currentTimeMillis();
        long start30 = LocalDate.now(tz).minusDays(29).atStartOfDay(tz).toInstant().toEpochMilli();
        java.util.Map<String, Object> adh =
                MedicareApp.get().services().doses().computeAdherence(user.id, start30, now);

        Double adherence = (Double) adh.get("adherence");
        ((TextView) findViewById(R.id.adherence_value)).setText(
                adherence == null ? "—" : Math.round(adherence * 100) + "%");
        ((TextView) findViewById(R.id.adherence_detail)).setText(
                "Taken " + adh.get("taken") + " · Skipped " + adh.get("skipped")
                        + " · Forgotten " + adh.get("forgotten"));

        // 7-day taken bars
        List<BarChartView.Bar> bars = new ArrayList<>();
        String[] dayLabels = {"M", "T", "W", "T", "F", "S", "S"};
        for (int i = 6; i >= 0; i--) {
            LocalDate d = LocalDate.now(tz).minusDays(i);
            long s = d.atStartOfDay(tz).toInstant().toEpochMilli();
            long e = d.plusDays(1).atStartOfDay(tz).toInstant().toEpochMilli();
            int taken = 0;
            for (DoseEvent de : MedicareApp.get().services().doses().listInRange(user.id, s, e, false))
                if (de.status == DoseStatus.TAKEN) taken++;
            String label = dayLabels[d.getDayOfWeek().getValue() - 1];
            bars.add(new BarChartView.Bar(label, taken,
                    ContextCompat.getColor(this, taken > 0 ? R.color.teal_600 : R.color.navy_300)));
        }
        ((BarChartView) findViewById(R.id.chart)).setBars(bars);

        // summary rows
        LinearLayout rows = findViewById(R.id.stat_rows);
        int medicines = MedicareApp.get().services().medicines().listForUser(user.id, false).size();
        int totalDoses = MedicareApp.get().services().doses().list(user.id, null, null, null, null, null, 100000, 0).size();
        int low = MedicareApp.get().services().inventory().listLowStock(user.id).size()
                + MedicareApp.get().services().inventory().listOutOfStock(user.id).size();
        addRow(rows, "Active medicines", String.valueOf(medicines));
        addRow(rows, "Total dose records", String.valueOf(totalDoses));
        addRow(rows, "Low / out of stock", String.valueOf(low));
    }

    private void addRow(LinearLayout parent, String key, String value) {
        android.view.View v = LayoutInflater.from(this).inflate(R.layout.item_kv, parent, false);
        ((TextView) v.findViewById(R.id.kv_key)).setText(key);
        ((TextView) v.findViewById(R.id.kv_value)).setText(value);
        parent.addView(v);
    }

    private static ZoneId safeZone(String z) {
        try { return ZoneId.of(z == null ? "UTC" : z); } catch (Exception e) { return ZoneId.systemDefault(); }
    }
}
