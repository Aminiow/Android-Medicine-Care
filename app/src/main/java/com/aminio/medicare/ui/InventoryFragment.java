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
import com.aminio.medicare.model.Inventory;
import com.aminio.medicare.model.User;

import java.util.ArrayList;
import java.util.List;

public class InventoryFragment extends BaseFragment {

    private final List<Inventory> data = new ArrayList<>();
    private InvAdapter adapter;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_inventory, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        RecyclerView list = view.findViewById(R.id.inventory_list);
        list.setLayoutManager(new LinearLayoutManager(requireContext()));
        adapter = new InvAdapter();
        list.setAdapter(adapter);
    }

    @Override
    public void onResume() {
        super.onResume();
        User u = currentUser();
        if (u == null) return;
        data.clear();
        List<Inventory> all = services().inventory().listForUser(u.id);
        // low / out first
        all.sort((a, b) -> Boolean.compare(!a.isLow() && !a.isOut(), !b.isLow() && !b.isOut()));
        data.addAll(all);
        if (adapter != null) adapter.notifyDataSetChanged();
    }

    private class InvAdapter extends RecyclerView.Adapter<InvAdapter.VH> {
        @NonNull @Override
        public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_inventory, parent, false);
            return new VH(v);
        }

        @Override
        public void onBindViewHolder(@NonNull VH h, int position) {
            Inventory inv = data.get(position);
            h.name.setText(inv.medicineName != null ? inv.medicineName : ("#" + inv.medicineId));
            h.qty.setText(inv.currentQuantity.toPlainString() + " " + inv.unit);
            if (inv.isOut()) {
                h.badge.setText("Out"); h.badge.setTextColor(color(R.color.danger)); h.badge.setBackgroundColor(color(R.color.danger_bg));
                h.badge.setVisibility(View.VISIBLE);
            } else if (inv.isLow()) {
                h.badge.setText("Low"); h.badge.setTextColor(color(R.color.warning)); h.badge.setBackgroundColor(color(R.color.warning_bg));
                h.badge.setVisibility(View.VISIBLE);
            } else {
                h.badge.setVisibility(View.GONE);
            }
            h.itemView.setOnClickListener(v -> startActivity(
                    new Intent(requireContext(), InventoryDetailActivity.class)
                            .putExtra("medicine_id", inv.medicineId)));
        }

        @Override public int getItemCount() { return data.size(); }

        private int color(int res) { return getResources().getColor(res); }

        class VH extends RecyclerView.ViewHolder {
            TextView name, qty, badge;
            VH(@NonNull View v) {
                super(v);
                name = v.findViewById(R.id.inv_name);
                qty = v.findViewById(R.id.inv_qty);
                badge = v.findViewById(R.id.inv_badge);
            }
        }
    }
}
