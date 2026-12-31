package com.aminio.medicare.ui;

import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.aminio.medicare.MedicareApp;
import com.aminio.medicare.R;
import com.aminio.medicare.model.AppNotification;
import com.aminio.medicare.model.User;
import com.google.android.material.appbar.MaterialToolbar;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class NotificationsActivity extends AppCompatActivity {

    private final List<AppNotification> data = new ArrayList<>();
    private NotifAdapter adapter;
    private User user;
    private final SimpleDateFormat fmt = new SimpleDateFormat("d MMM HH:mm", Locale.getDefault());

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_list);
        user = MedicareApp.get().services().session().current();
        MaterialToolbar tb = findViewById(R.id.toolbar);
        tb.setTitle(R.string.section_notifications);
        tb.setNavigationOnClickListener(v -> finish());
        tb.inflateMenu(R.menu.menu_notifications);
        tb.setOnMenuItemClickListener(mi -> {
            if (mi.getItemId() == R.id.action_mark_all) {
                MedicareApp.get().services().notifications().markAllRead(user.id);
                load();
                return true;
            }
            return false;
        });

        RecyclerView list = findViewById(R.id.list);
        list.setLayoutManager(new LinearLayoutManager(this));
        adapter = new NotifAdapter();
        list.setAdapter(adapter);
        load();
    }

    private void load() {
        data.clear();
        data.addAll(MedicareApp.get().services().notifications().list(user.id, false, 200));
        adapter.notifyDataSetChanged();
        findViewById(R.id.empty).setVisibility(data.isEmpty() ? View.VISIBLE : View.GONE);
        ((TextView) findViewById(R.id.empty)).setText(R.string.empty_no_notifications);
    }

    private class NotifAdapter extends RecyclerView.Adapter<NotifAdapter.VH> {
        @NonNull @Override
        public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_notification, parent, false);
            return new VH(v);
        }
        @Override
        public void onBindViewHolder(@NonNull VH h, int position) {
            AppNotification n = data.get(position);
            h.title.setText(n.title);
            h.message.setText(n.message + " · " + fmt.format(new Date(n.createdAt)));
            h.dot.setBackgroundResource(n.isRead ? R.drawable.dot_muted : R.drawable.dot_info);
            h.itemView.setOnClickListener(v -> {
                if (!n.isRead) {
                    MedicareApp.get().services().notifications().markRead(n.id);
                    load();
                }
                if (n.relatedDoseId != null)
                    startActivity(new Intent(NotificationsActivity.this, DoseDetailActivity.class)
                            .putExtra("dose_id", n.relatedDoseId));
            });
        }
        @Override public int getItemCount() { return data.size(); }
        class VH extends RecyclerView.ViewHolder {
            TextView title, message; View dot;
            VH(@NonNull View v) {
                super(v);
                title = v.findViewById(R.id.notif_title);
                message = v.findViewById(R.id.notif_message);
                dot = v.findViewById(R.id.notif_dot);
            }
        }
    }
}
