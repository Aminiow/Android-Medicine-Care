package com.aminio.medicare.ui;

import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.aminio.medicare.R;
import com.aminio.medicare.model.User;

import java.util.ArrayList;
import java.util.List;

public class MoreFragment extends BaseFragment {

    private static final class Row {
        final int icon, title; final Runnable action; @Nullable Integer badge;
        Row(int icon, int title, Runnable action) { this.icon = icon; this.title = title; this.action = action; }
        Row badge(int b) { this.badge = b; return this; }
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_more, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        RecyclerView list = view.findViewById(R.id.more_list);
        list.setLayoutManager(new LinearLayoutManager(requireContext()));
        list.setAdapter(new RowAdapter(buildRows()));
    }

    private List<Row> buildRows() {
        List<Row> rows = new ArrayList<>();
        rows.add(new Row(R.drawable.ic_nav_calendar, R.string.section_history,
                () -> startActivity(new Intent(requireContext(), HistoryActivity.class))));
        rows.add(new Row(R.drawable.ic_nav_dashboard, R.string.section_statistics,
                () -> startActivity(new Intent(requireContext(), StatisticsActivity.class))));
        User u = currentUser();
        int unread = u == null ? 0 : services().notifications().unreadCount(u.id);
        rows.add(new Row(R.drawable.ic_nav_more, R.string.section_notifications,
                () -> startActivity(new Intent(requireContext(), NotificationsActivity.class)))
                .badge(unread));
        rows.add(new Row(R.drawable.ic_nav_inventory, R.string.section_settings,
                () -> startActivity(new Intent(requireContext(), SettingsActivity.class))));
        rows.add(new Row(R.drawable.ic_nav_pill, R.string.section_admin,
                () -> startActivity(new Intent(requireContext(), AdminActivity.class))));
        rows.add(new Row(R.drawable.ic_nav_dashboard, R.string.action_switch_profile, () -> {
            startActivity(new Intent(requireContext(), LoginActivity.class)
                    .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP));
        }));
        rows.add(new Row(R.drawable.ic_close, R.string.action_sign_out, () -> {
            services().session().signOut();
            startActivity(new Intent(requireContext(), LoginActivity.class)
                    .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_NEW_TASK));
            requireActivity().finish();
        }));
        return rows;
    }

    private static class RowAdapter extends RecyclerView.Adapter<RowAdapter.VH> {
        private final List<Row> rows;
        RowAdapter(List<Row> rows) { this.rows = rows; }
        @NonNull @Override
        public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_more_row, parent, false);
            return new VH(v);
        }
        @Override
        public void onBindViewHolder(@NonNull VH h, int position) {
            Row r = rows.get(position);
            h.icon.setImageResource(r.icon);
            h.title.setText(r.title);
            if (r.badge != null && r.badge > 0) { h.badge.setText(String.valueOf(r.badge)); h.badge.setVisibility(View.VISIBLE); }
            else h.badge.setVisibility(View.GONE);
            h.itemView.setOnClickListener(v -> r.action.run());
        }
        @Override public int getItemCount() { return rows.size(); }
        static class VH extends RecyclerView.ViewHolder {
            ImageView icon; TextView title, badge;
            VH(@NonNull View v) {
                super(v);
                icon = v.findViewById(R.id.row_icon);
                title = v.findViewById(R.id.row_title);
                badge = v.findViewById(R.id.row_badge);
            }
        }
    }
}
