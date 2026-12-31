package com.aminio.medicare.ui;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.text.InputType;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.app.AppCompatDelegate;
import androidx.core.app.NotificationManagerCompat;

import com.aminio.medicare.MedicareApp;
import com.aminio.medicare.R;
import com.aminio.medicare.auth.PasswordUtil;
import com.aminio.medicare.data.BackupService;
import com.aminio.medicare.model.User;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.textfield.MaterialAutoCompleteTextView;

public class SettingsActivity extends AppCompatActivity {

    private static final String[] LABELS = {"System", "Light", "Dark"};
    private static final int[] MODES = {
            AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM,
            AppCompatDelegate.MODE_NIGHT_NO,
            AppCompatDelegate.MODE_NIGHT_YES};

    private ActivityResultLauncher<Intent> exportLauncher;
    private ActivityResultLauncher<Intent> importLauncher;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_settings);
        MaterialToolbar tb = findViewById(R.id.toolbar);
        tb.setTitle(R.string.section_settings);
        tb.setNavigationOnClickListener(v -> finish());

        exportLauncher = registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), r -> {
            if (r.getResultCode() == RESULT_OK && r.getData() != null && r.getData().getData() != null) {
                doExport(r.getData().getData());
            }
        });
        importLauncher = registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), r -> {
            if (r.getResultCode() == RESULT_OK && r.getData() != null && r.getData().getData() != null) {
                doImport(r.getData().getData());
            }
        });

        User u = MedicareApp.get().services().session().current();
        MaterialAutoCompleteTextView theme = findViewById(R.id.theme_field);
        theme.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_list_item_1, LABELS));
        String current = u == null ? "system" : u.theme;
        theme.setText(indexFor(current) >= 0 ? LABELS[indexFor(current)] : LABELS[0], false);
        theme.setOnItemClickListener((p, v, pos, id) -> {
            AppCompatDelegate.setDefaultNightMode(MODES[pos]);
            if (u != null) {
                u.theme = pos == 0 ? "system" : pos == 1 ? "light" : "dark";
                MedicareApp.get().services().users().update(u);
            }
        });

        findViewById(R.id.btn_notif_perm).setOnClickListener(v -> {
            if (NotificationManagerCompat.from(this).areNotificationsEnabled()) {
                Toast.makeText(this, "Notifications already enabled", Toast.LENGTH_SHORT).show();
            } else {
                try {
                    startActivity(new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                            .putExtra(Settings.EXTRA_APP_PACKAGE, getPackageName()));
                } catch (Exception e) {
                    startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                            Uri.parse("package:" + getPackageName())));
                }
            }
        });

        findViewById(R.id.btn_change_password).setOnClickListener(v -> changePassword(u));
        findViewById(R.id.btn_backup).setOnClickListener(v -> {
            Intent i = new Intent(Intent.ACTION_CREATE_DOCUMENT)
                    .addCategory(Intent.CATEGORY_OPENABLE)
                    .setType("application/json")
                    .putExtra(Intent.EXTRA_TITLE, "medicare-backup-" + System.currentTimeMillis() + ".json");
            exportLauncher.launch(Intent.createChooser(i, "Save backup"));
        });
        findViewById(R.id.btn_restore).setOnClickListener(v -> {
            new AlertDialog.Builder(this)
                    .setTitle(R.string.action_restore)
                    .setMessage("Restoring replaces ALL current data on this device. Make sure you have a recent backup. Continue?")
                    .setPositiveButton("Choose backup file", (d, w) -> {
                        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT)
                                .addCategory(Intent.CATEGORY_OPENABLE)
                                .setType("*/*");
                        importLauncher.launch(i);
                    })
                    .setNegativeButton(R.string.action_cancel, null)
                    .show();
        });
    }

    private void changePassword(User u) {
        if (u == null) return;
        LinearLayout layout = new LinearLayout(this);
        int pad = (int) (24 * getResources().getDisplayMetrics().density);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(pad, pad, pad, 0);
        EditText cur = new EditText(this);
        cur.setHint(R.string.field_current_password);
        cur.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        EditText nw = new EditText(this);
        nw.setHint(R.string.field_new_password);
        nw.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        layout.addView(cur);
        layout.addView(nw);
        new AlertDialog.Builder(this)
                .setTitle(R.string.action_change_password)
                .setView(layout)
                .setPositiveButton(R.string.action_save, (d, w) -> {
                    String c = cur.getText().toString();
                    String n = nw.getText().toString();
                    if (!PasswordUtil.verify(c, u.passwordHash)) { toast("Current password is incorrect"); return; }
                    if (n.length() < 4) { toast("New password too short"); return; }
                    MedicareApp.get().services().users().setPassword(u.id, n);
                    u.passwordHash = MedicareApp.get().services().users().findById(u.id).passwordHash;
                    toast("Password changed");
                })
                .setNegativeButton(R.string.action_cancel, null)
                .show();
    }

    private void doExport(Uri uri) {
        try {
            new BackupService(MedicareApp.get().db()).writeTo(this, uri);
            toast("Backup exported");
        } catch (Exception e) {
            toast("Export failed: " + e.getMessage());
        }
    }

    private void doImport(Uri uri) {
        try {
            BackupService svc = new BackupService(MedicareApp.get().db());
            String json = svc.readFrom(this, uri);
            BackupService.Snapshot snap = svc.parse(json);
            svc.restore(snap);
            MedicareApp.get().services().session().signOut();
            toast("Backup restored");
            startActivity(new Intent(this, LoginActivity.class)
                    .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_NEW_TASK));
            finish();
        } catch (Exception e) {
            toast("Restore failed: " + e.getMessage());
        }
    }

    private void toast(String m) { Toast.makeText(this, m, Toast.LENGTH_SHORT).show(); }

    private int indexFor(String theme) {
        if ("light".equals(theme)) return 1;
        if ("dark".equals(theme)) return 2;
        return 0;
    }
}

