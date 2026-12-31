package com.aminio.medicare.ui;

import android.os.Bundle;
import android.widget.ArrayAdapter;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.aminio.medicare.MedicareApp;
import com.aminio.medicare.R;
import com.aminio.medicare.model.Enums.MedicineCategory;
import com.aminio.medicare.model.Medicine;
import com.aminio.medicare.model.User;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.textfield.MaterialAutoCompleteTextView;
import com.google.android.material.textfield.TextInputEditText;

import java.math.BigDecimal;

public class MedicineEditActivity extends AppCompatActivity {

    private long medicineId;
    private Medicine existing;
    private User user;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_medicine_edit);
        user = MedicareApp.get().services().session().current();
        medicineId = getIntent().getLongExtra("medicine_id", 0);
        if (medicineId > 0) existing = MedicareApp.get().services().medicines().findById(medicineId);

        MaterialToolbar tb = findViewById(R.id.toolbar);
        tb.setTitle(existing == null ? R.string.section_add_medicine : R.string.section_edit_medicine);
        tb.setNavigationOnClickListener(v -> finish());
        tb.setOnMenuItemClickListener(mi -> {
            if (mi.getItemId() == R.id.action_save) { save(); return true; }
            return false;
        });

        MaterialAutoCompleteTextView cat = findViewById(R.id.f_category);
        String[] labels = {"Tablet", "Capsule", "Syrup", "Liquid", "Injection", "Cream",
                "Ointment", "Drops", "Spray", "Inhaler", "Powder", "Other"};
        cat.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_list_item_1, labels));
        cat.setText(labels[0], false);

        if (existing != null) prefill(cat);
    }

    private void prefill(MaterialAutoCompleteTextView cat) {
        set(R.id.f_name, existing.name);
        set(R.id.f_dose_amount, dec(existing.doseAmount));
        set(R.id.f_dose_unit, existing.doseUnit);
        set(R.id.f_max_daily, dec(existing.maxDailyAmount));
        set(R.id.f_min_interval, existing.minIntervalMinutes == null ? null : String.valueOf(existing.minIntervalMinutes));
        set(R.id.f_notes, existing.notes);
        cat.setText(capitalise(existing.category.code), false);
    }

    private void save() {
        String name = get(R.id.f_name).trim();
        if (name.isEmpty()) { toast("Name is required"); return; }
        BigDecimal doseAmount = parse(R.id.f_dose_amount);
        String unit = get(R.id.f_dose_unit).trim();
        BigDecimal maxDaily = parse(R.id.f_max_daily);
        String minInt = get(R.id.f_min_interval).trim();
        BigDecimal invInitial = parse(R.id.f_inv_initial);
        BigDecimal invLow = parse(R.id.f_inv_low);
        MedicineCategory category = categoryFromLabel(findViewById(R.id.f_category) instanceof MaterialAutoCompleteTextView
                ? ((MaterialAutoCompleteTextView) findViewById(R.id.f_category)).getText().toString() : "Tablet");

        Medicine m = existing != null ? existing : new Medicine();
        m.userId = user.id;
        m.name = name;
        m.category = category;
        m.doseAmount = doseAmount;
        m.doseUnit = unit.isEmpty() ? null : unit;
        m.maxDailyAmount = maxDaily;
        m.minIntervalMinutes = minInt.isEmpty() ? null : Integer.parseInt(minInt);
        m.notes = emptyToNull(get(R.id.f_notes));
        m.isActive = true;

        long id;
        if (existing != null) {
            MedicareApp.get().services().medicines().update(m);
            id = m.id;
        } else {
            id = MedicareApp.get().services().medicines().insert(m);
        }

        if (invInitial != null && invInitial.signum() > 0) {
            try {
                MedicareApp.get().services().inventory().createInventoryForMedicine(
                        user.id, id, invInitial, unit.isEmpty() ? "units" : unit, invLow,
                        com.aminio.medicare.model.Enums.InventoryType.COUNTABLE);
            } catch (RuntimeException e) {
                toast("Medicine saved, but inventory: " + e.getMessage());
                finish();
                return;
            }
        }
        toast(existing == null ? "Medicine added" : "Medicine updated");
        finish();
    }

    private static MedicineCategory categoryFromLabel(String label) {
        for (MedicineCategory c : MedicineCategory.values())
            if (c.code.equalsIgnoreCase(label)) return c;
        return MedicineCategory.TABLET;
    }

    private void set(int id, String v) { ((TextInputEditText) findViewById(id)).setText(v == null ? "" : v); }
    private String get(int id) { CharSequence s = ((TextInputEditText) findViewById(id)).getText(); return s == null ? "" : s.toString(); }
    private BigDecimal parse(int id) {
        String s = get(id).trim();
        if (s.isEmpty()) return null;
        try { return new BigDecimal(s); } catch (NumberFormatException e) { return null; }
    }
    private static String dec(BigDecimal b) { return b == null ? null : b.toPlainString(); }
    private static String emptyToNull(String s) { return s == null || s.trim().isEmpty() ? null : s.trim(); }
    private static String capitalise(String s) { return s.isEmpty() ? s : s.substring(0, 1).toUpperCase() + s.substring(1); }
    private void toast(String m) { Toast.makeText(this, m, Toast.LENGTH_SHORT).show(); }
}
