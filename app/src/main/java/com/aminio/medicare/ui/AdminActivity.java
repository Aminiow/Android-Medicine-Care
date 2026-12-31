package com.aminio.medicare.ui;

import android.os.Bundle;
import android.text.InputType;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.aminio.medicare.MedicareApp;
import com.aminio.medicare.R;
import com.aminio.medicare.auth.AuthService;
import com.aminio.medicare.model.AuditLog;
import com.aminio.medicare.model.Enums.UserRole;
import com.aminio.medicare.model.User;
import com.google.android.material.appbar.MaterialToolbar;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/** Owner administration: manage local profiles and inspect the audit trail. */
public class AdminActivity extends AppCompatActivity {

    private final List<User> profiles = new ArrayList<>();
    private ProfileAdapter adapter;
    private User current;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_list);
        current = MedicareApp.get().services().session().current();
        MaterialToolbar tb = findViewById(R.id.toolbar);
        tb.setTitle(R.string.section_admin);
        tb.setNavigationOnClickListener(v -> finish());
        tb.inflateMenu(R.menu.menu_admin);
        tb.setOnMenuItemClickListener(mi -> {
            if (mi.getItemId() == R.id.action_add_profile) { addProfile(); return true; }
            if (mi.getItemId() == R.id.action_audit) { showAudit(); return true; }
            return false;
        });

        RecyclerView list = findViewById(R.id.list);
        list.setLayoutManager(new LinearLayoutManager(this));
        adapter = new ProfileAdapter();
        list.setAdapter(adapter);
        load();
    }

    private void load() {
        profiles.clear();
        profiles.addAll(MedicareApp.get().services().users().listAll());
        adapter.notifyDataSetChanged();
        findViewById(R.id.empty).setVisibility(profiles.isEmpty() ? View.VISIBLE : View.GONE);
    }

    private void addProfile() {
        if (current == null || !current.role.isOwner()) {
            Toast.makeText(this, "Only the owner can add profiles", Toast.LENGTH_SHORT).show();
            return;
        }
        View v = LayoutInflater.from(this).inflate(R.layout.activity_owner_setup, null);
        EditText first = v.findViewById(R.id.first_name);
        EditText last = v.findViewById(R.id.last_name);
        EditText user = v.findViewById(R.id.username);
        EditText pass = v.findViewById(R.id.password);
        ((TextView) v.findViewById(R.id.create_owner)).setVisibility(View.GONE);
        new AlertDialog.Builder(this)
                .setTitle(R.string.action_add_profile)
                .setView(v)
                .setPositiveButton(R.string.action_save, (d, w) -> {
                    try {
                        new AuthService(MedicareApp.get().services()).createProfile(
                                first.getText().toString(), last.getText().toString(),
                                user.getText().toString(), pass.getText().toString(), UserRole.USER);
                        load();
                    } catch (RuntimeException e) {
                        Toast.makeText(this, e.getMessage(), Toast.LENGTH_LONG).show();
                    }
                })
                .setNegativeButton(R.string.action_cancel, null)
                .show();
    }

    private void resetPassword(User u) {
        EditText input = new EditText(this);
        input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        input.setHint(R.string.login_password_hint);
        new AlertDialog.Builder(this)
                .setTitle("Reset password · " + u.displayName())
                .setView(input)
                .setPositiveButton(R.string.action_save, (d, w) -> {
                    String pw = input.getText().toString();
                    if (pw.length() < 4) { Toast.makeText(this, "Too short", Toast.LENGTH_SHORT).show(); return; }
                    MedicareApp.get().services().users().setPassword(u.id, pw);
                    Toast.makeText(this, "Password reset", Toast.LENGTH_SHORT).show();
                })
                .setNegativeButton(R.string.action_cancel, null)
                .show();
    }

    private void showAudit() {
        List<AuditLog> logs = MedicareApp.get().services().audit().list(100, 0);
        StringBuilder sb = new StringBuilder();
        SimpleDateFormat f = new SimpleDateFormat("d MMM HH:mm", Locale.getDefault());
        for (AuditLog a : logs) {
            sb.append(f.format(new Date(a.createdAt))).append("  ").append(a.action);
            if (a.resourceType != null) sb.append(" · ").append(a.resourceType).append("#").append(a.resourceId);
            sb.append("\n");
        }
        new AlertDialog.Builder(this)
                .setTitle("Audit log")
                .setMessage(logs.isEmpty() ? "No entries" : sb.toString())
                .setPositiveButton(android.R.string.ok, null)
                .show();
    }

    private FrameLayout pad(View v) {
        FrameLayout wrap = new FrameLayout(this);
        int p = (int) (24 * getResources().getDisplayMetrics().density);
        wrap.setPadding(p, p, p, 0);
        wrap.addView(v);
        return wrap;
    }

    private class ProfileAdapter extends RecyclerView.Adapter<ProfileAdapter.VH> {
        @NonNull @Override
        public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_profile, parent, false);
            return new VH(v);
        }
        @Override
        public void onBindViewHolder(@NonNull VH h, int position) {
            User u = profiles.get(position);
            h.name.setText(u.displayName());
            h.role.setText(capitalise(u.role.code) + (u.id == current.id ? " · you" : ""));
            String nm = u.displayName();
            h.avatar.setText(nm.isEmpty() ? "?" : nm.substring(0, 1).toUpperCase());
            h.itemView.setOnClickListener(v -> {
                if (u.role == UserRole.OWNER) { Toast.makeText(AdminActivity.this, "Cannot modify the owner", Toast.LENGTH_SHORT).show(); return; }
                new AlertDialog.Builder(AdminActivity.this)
                        .setTitle(u.displayName())
                        .setItems(new String[]{"Reset password", "Remove profile"}, (d, which) -> {
                            if (which == 0) resetPassword(u);
                            else confirmDelete(u);
                        })
                        .show();
            });
        }
        @Override public int getItemCount() { return profiles.size(); }
        private String capitalise(String s) { return s.isEmpty() ? s : s.substring(0, 1).toUpperCase() + s.substring(1); }
        class VH extends RecyclerView.ViewHolder {
            TextView name, role, avatar;
            VH(@NonNull View v) {
                super(v);
                name = v.findViewById(R.id.profile_name);
                role = v.findViewById(R.id.profile_role);
                avatar = v.findViewById(R.id.avatar);
            }
        }
    }

    private void confirmDelete(User u) {
        new AlertDialog.Builder(this)
                .setTitle("Remove profile")
                .setMessage("This deletes " + u.displayName() + " and all their medicines, schedules, doses and inventory. This cannot be undone.")
                .setPositiveButton(R.string.action_delete, (d, w) -> {
                    MedicareApp.get().services().users().delete(u.id);
                    load();
                })
                .setNegativeButton(R.string.action_cancel, null)
                .show();
    }
}
