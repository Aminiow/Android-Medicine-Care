package com.aminio.medicare.ui;

import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.aminio.medicare.R;
import com.aminio.medicare.model.Enums.InventoryType;
import com.aminio.medicare.model.Medicine;
import com.aminio.medicare.model.User;
import com.google.android.material.floatingactionbutton.FloatingActionButton;

import java.util.ArrayList;
import java.util.List;

public class MedicinesFragment extends BaseFragment {

    private final List<Medicine> data = new ArrayList<>();
    private MedicineAdapter adapter;
    private View emptyView;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_medicines, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        RecyclerView list = view.findViewById(R.id.medicine_list);
        list.setLayoutManager(new LinearLayoutManager(requireContext()));
        adapter = new MedicineAdapter();
        list.setAdapter(adapter);
        emptyView = view.findViewById(R.id.empty_state);
        view.findViewById(R.id.fab_add).setOnClickListener(v ->
                startActivity(new Intent(requireContext(), MedicineEditActivity.class)));
    }

    @Override
    public void onResume() {
        super.onResume();
        User u = currentUser();
        if (u == null) return;
        data.clear();
        data.addAll(services().medicines().listForUser(u.id, false));
        if (adapter != null) adapter.notifyDataSetChanged();
        if (emptyView != null) emptyView.setVisibility(data.isEmpty() ? View.VISIBLE : View.GONE);
    }

    private class MedicineAdapter extends RecyclerView.Adapter<MedicineAdapter.VH> {
        @NonNull @Override
        public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_medicine, parent, false);
            return new VH(v);
        }

        @Override
        public void onBindViewHolder(@NonNull VH h, int position) {
            Medicine m = data.get(position);
            h.name.setText(m.name);
            String meta = m.category.code;
            if (m.doseAmount != null) meta += " · " + m.doseAmount.toPlainString() + " "
                    + (m.doseUnit == null ? "" : m.doseUnit);
            h.meta.setText(meta);
            h.avatar.setText(m.name.isEmpty() ? "?" : m.name.substring(0, 1).toUpperCase());
            h.avatar.setBackgroundResource(R.drawable.bg_circle_primary);

            if (m.isPaused) {
                h.badge.setText("Paused");
                h.badge.setTextColor(getResources().getColor(R.color.warning));
                h.badge.setBackgroundColor(getResources().getColor(R.color.warning_bg));
                h.badge.setVisibility(View.VISIBLE);
            } else {
                h.badge.setVisibility(View.GONE);
            }
            h.itemView.setOnClickListener(v -> startActivity(
                    new Intent(requireContext(), MedicineDetailActivity.class)
                            .putExtra("medicine_id", m.id)));
        }

        @Override public int getItemCount() { return data.size(); }

        class VH extends RecyclerView.ViewHolder {
            TextView name, meta, avatar, badge;
            VH(@NonNull View v) {
                super(v);
                name = v.findViewById(R.id.med_name);
                meta = v.findViewById(R.id.med_meta);
                avatar = v.findViewById(R.id.med_avatar);
                badge = v.findViewById(R.id.med_badge);
            }
        }
    }
}
