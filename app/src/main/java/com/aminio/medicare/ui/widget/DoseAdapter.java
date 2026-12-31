package com.aminio.medicare.ui.widget;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;

import com.aminio.medicare.R;
import com.aminio.medicare.domain.DoseStateMachine;
import com.aminio.medicare.model.DoseEvent;
import com.aminio.medicare.model.Enums.DoseStatus;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/** Renders dose cards with semantic status colouring and inline quick actions. */
public class DoseAdapter extends RecyclerView.Adapter<DoseAdapter.VH> {

    public interface Listener {
        void onTaken(DoseEvent dose);
        void onSkip(DoseEvent dose);
        void onMore(DoseEvent dose);
    }

    private final List<DoseEvent> data;
    private final Listener listener;
    private final boolean showActions;
    private final SimpleDateFormat timeFmt = new SimpleDateFormat("HH:mm", Locale.getDefault());

    public DoseAdapter(List<DoseEvent> data, Listener listener, boolean showActions) {
        this.data = data;
        this.listener = listener;
        this.showActions = showActions;
    }

    @NonNull @Override
    public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_dose, parent, false);
        return new VH(v);
    }

    @Override
    public void onBindViewHolder(@NonNull VH h, int position) {
        DoseEvent d = data.get(position);
        h.time.setText(timeFmt.format(new Date(d.scheduledAt)));
        h.name.setText(d.medicineName != null ? d.medicineName : ("#" + d.medicineId));

        boolean overdue = DoseStateMachine.isOverdue(d, System.currentTimeMillis());
        String label = statusLabel(d.status, overdue);
        h.status.setText(label);
        int color = statusColor(h.itemView.getContext(), d.status, overdue);
        h.status.setTextColor(color);
        h.status.setBackgroundResource(R.drawable.bg_status_pill);
        h.status.getBackground().setTint(bgColor(h.itemView.getContext(), d.status, overdue));
        h.dot.setBackgroundResource(dotRes(d.status, overdue));

        if (d.quantityConsumed != null) {
            h.qty.setText(d.quantityConsumed.toPlainString() + " " +
                    (d.quantityConsumedUnit == null ? "" : d.quantityConsumedUnit));
            h.qty.setVisibility(View.VISIBLE);
        } else {
            h.qty.setVisibility(View.GONE);
        }

        boolean upcoming = d.status == DoseStatus.UPCOMING;
        h.actions.setVisibility(showActions && (upcoming || d.isActed()) ? View.VISIBLE : View.GONE);
        h.btnTaken.setVisibility(upcoming ? View.VISIBLE : View.GONE);
        h.btnSkip.setVisibility(upcoming ? View.VISIBLE : View.GONE);
        h.btnTaken.setOnClickListener(v -> { if (listener != null) listener.onTaken(d); });
        h.btnSkip.setOnClickListener(v -> { if (listener != null) listener.onSkip(d); });
        h.btnMore.setOnClickListener(v -> { if (listener != null) listener.onMore(d); });
        h.itemView.setOnClickListener(v -> { if (listener != null) listener.onMore(d); });
    }

    @Override public int getItemCount() { return data.size(); }

    public void replace(List<DoseEvent> newData) {
        data.clear();
        data.addAll(newData);
        notifyDataSetChanged();
    }

    private static String statusLabel(DoseStatus s, boolean overdue) {
        if (s == DoseStatus.UPCOMING && overdue) return "Overdue";
        switch (s) {
            case TAKEN: return "Taken";
            case FORGOTTEN: return "Forgotten";
            case SKIPPED: return "Skipped";
            case CANCELLED: return "Cancelled";
            default: return overdue ? "Overdue" : "Upcoming";
        }
    }

    private static int statusColor(android.content.Context c, DoseStatus s, boolean overdue) {
        if (s == DoseStatus.TAKEN) return ContextCompat.getColor(c, R.color.success);
        if (s == DoseStatus.UPCOMING && overdue) return ContextCompat.getColor(c, R.color.danger);
        if (s == DoseStatus.SKIPPED || s == DoseStatus.FORGOTTEN) return ContextCompat.getColor(c, R.color.warning);
        if (s == DoseStatus.UPCOMING) return ContextCompat.getColor(c, R.color.info);
        return ContextCompat.getColor(c, R.color.navy_500);
    }

    private static int bgColor(android.content.Context c, DoseStatus s, boolean overdue) {
        if (s == DoseStatus.TAKEN) return ContextCompat.getColor(c, R.color.success_bg);
        if (s == DoseStatus.UPCOMING && overdue) return ContextCompat.getColor(c, R.color.danger_bg);
        if (s == DoseStatus.SKIPPED || s == DoseStatus.FORGOTTEN) return ContextCompat.getColor(c, R.color.warning_bg);
        if (s == DoseStatus.UPCOMING) return ContextCompat.getColor(c, R.color.info_bg);
        return ContextCompat.getColor(c, R.color.navy_100);
    }

    private static int dotRes(DoseStatus s, boolean overdue) {
        if (s == DoseStatus.TAKEN) return R.drawable.dot_success;
        if (s == DoseStatus.UPCOMING && overdue) return R.drawable.dot_danger;
        if (s == DoseStatus.SKIPPED || s == DoseStatus.FORGOTTEN) return R.drawable.dot_warning;
        if (s == DoseStatus.UPCOMING) return R.drawable.dot_info;
        return R.drawable.dot_muted;
    }

    static class VH extends RecyclerView.ViewHolder {
        TextView time, status, name, qty;
        View dot, actions;
        Button btnTaken, btnSkip, btnMore;
        VH(@NonNull View v) {
            super(v);
            time = v.findViewById(R.id.dose_time);
            status = v.findViewById(R.id.dose_status);
            name = v.findViewById(R.id.dose_name);
            qty = v.findViewById(R.id.dose_qty);
            dot = v.findViewById(R.id.status_dot);
            actions = v.findViewById(R.id.action_row);
            btnTaken = v.findViewById(R.id.btn_taken);
            btnSkip = v.findViewById(R.id.btn_skip);
            btnMore = v.findViewById(R.id.btn_more);
        }
    }
}
