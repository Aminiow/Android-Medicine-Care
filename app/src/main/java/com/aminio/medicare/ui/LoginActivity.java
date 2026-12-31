package com.aminio.medicare.ui;

import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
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
import com.aminio.medicare.model.User;
import com.google.android.material.textfield.TextInputEditText;

import java.util.List;

/** Profile selection + password unlock. */
public class LoginActivity extends AppCompatActivity {

    private final AuthService auth = new AuthService(MedicareApp.get().services());

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_login);

        if (auth.needsSetup()) {
            startActivity(new Intent(this, OwnerSetupActivity.class));
            finish();
            return;
        }

        RecyclerView list = findViewById(R.id.profile_list);
        list.setLayoutManager(new LinearLayoutManager(this));
        List<User> profiles = auth.profiles();
        list.setAdapter(new ProfileAdapter(profiles, this::promptUnlock));
    }

    private void promptUnlock(User u) {
        View v = LayoutInflater.from(this).inflate(R.layout.dialog_password, null);
        ((TextView) v.findViewById(R.id.unlock_title)).setText(
                getString(R.string.login_title) + " — " + u.displayName());
        TextInputEditText pw = v.findViewById(R.id.unlock_password);

        new AlertDialog.Builder(this)
                .setView(v)
                .setPositiveButton(R.string.login_sign_in, (d, w) -> {
                    String password = pw.getText() == null ? "" : pw.getText().toString();
                    try {
                        auth.unlock(u.id, password);
                        startActivity(new Intent(this, MainActivity.class)
                                .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP));
                        finish();
                    } catch (AuthService.LockedException | AuthService.BadCredentialsException e) {
                        Toast.makeText(this, e.getMessage(), Toast.LENGTH_LONG).show();
                    }
                })
                .setNegativeButton(R.string.action_cancel, null)
                .show();
    }

    private interface OnPick { void onPick(User u); }

    private static class ProfileAdapter extends RecyclerView.Adapter<ProfileAdapter.VH> {
        private final List<User> data;
        private final OnPick onPick;
        ProfileAdapter(List<User> data, OnPick onPick) { this.data = data; this.onPick = onPick; }

        @NonNull @Override
        public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_profile, parent, false);
            return new VH(v);
        }

        @Override
        public void onBindViewHolder(@NonNull VH h, int position) {
            User u = data.get(position);
            h.name.setText(u.displayName());
            h.role.setText(capitalise(u.role.code));
            String nm = u.displayName();
            h.avatar.setText(nm.isEmpty() ? "?" : nm.substring(0, 1).toUpperCase());
            h.itemView.setOnClickListener(v -> onPick.onPick(u));
        }

        @Override public int getItemCount() { return data.size(); }

        private static String capitalise(String s) {
            if (s == null || s.isEmpty()) return s;
            return s.substring(0, 1).toUpperCase() + s.substring(1);
        }

        static class VH extends RecyclerView.ViewHolder {
            TextView name, role, avatar;
            VH(@NonNull View v) {
                super(v);
                name = v.findViewById(R.id.profile_name);
                role = v.findViewById(R.id.profile_role);
                avatar = v.findViewById(R.id.avatar);
            }
        }
    }
}
