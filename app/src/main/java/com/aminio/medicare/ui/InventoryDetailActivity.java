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
import com.aminio.medicare.model.Inventory;
import com.aminio.medicare.model.InventoryTransaction;
import com.aminio.medicare.model.User;
import com.google.android.material.appbar.MaterialToolbar;

import java.math.BigDecimal;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class InventoryDetailActivity extends AppCompatActivity {

    private long medicineId;
    private User user;
    private final List<InventoryTransaction> txs = new ArrayList<>();
    private TxAdapter adapter;
    private final SimpleDateFormat fmt = new SimpleDateFormat("d MMM, HH:mm", Locale.getDefault());

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_inventory_detail);
        user = MedicareApp.get().services().session().current();
        medicineId = getIntent().getLongExtra("medicine_id", 0);

        MaterialToolbar tb = findViewById(R.id.toolbar);
        tb.setTitle("Inventory");
        tb.setNavigationOnClickListener(v -> finish());

        RecyclerView list = findViewById(R.id.tx_list);
        list.setLayoutManager(new LinearLayoutManager(this));
        adapter = new TxAdapter();
        list.setAdapter(adapter);

        findViewById(R.id.btn_refill).setOnClickListener(v ->
                promptNumber("Refill quantity", false, q -> {
                    MedicareApp.get().services().inventory().addRefill(user.id, medicineId, q, "Refill");
                    reload();
                }));
        findViewById(R.id.btn_adjust).setOnClickListener(v ->
                promptNumber("Set exact count", true, q -> {
                    MedicareApp.get().services().inventory().adjustStock(user.id, medicineId, q, "Manual adjustment");
                    reload();
                }));
    }

    @Override
    protected void onResume() {
        super.onResume();
        reload();
    }

    private void reload() {
        if (user == null) {
            user = MedicareApp.get().services().session().current();
            if (user == null) { finish(); return; }
        }
        Inventory inv = MedicareApp.get().services().inventory().getForMedicine(user.id, medicineId);
        if (inv == null) {
            ((TextView) findViewById(R.id.inv_detail_name)).setText("Not tracked");
            ((TextView) findViewById(R.id.inv_detail_qty)).setText("");
            txs.clear();
            adapter.notifyDataSetChanged();
            return;
        }
        String name = inv.medicineName != null ? inv.medicineName : ("#" + inv.medicineId);
        ((TextView) findViewById(R.id.inv_detail_name)).setText(name);
        ((TextView) findViewById(R.id.inv_detail_qty)).setText(
                inv.currentQuantity.toPlainString() + " " + inv.unit);

        txs.clear();
        txs.addAll(MedicareApp.get().services().inventory().listTransactions(user.id, medicineId, 200, 0));
        adapter.notifyDataSetChanged();
    }

    private interface NumCb { void onNumber(BigDecimal value); }

    private void promptNumber(String title, boolean allowZero, NumCb cb) {
        EditText input = new EditText(this);
        input.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        FrameLayout wrap = new FrameLayout(this);
        int pad = (int) (24 * getResources().getDisplayMetrics().density);
        wrap.setPadding(pad, pad, pad, 0);
        wrap.addView(input);
        new AlertDialog.Builder(this)
                .setTitle(title)
                .setView(wrap)
                .setPositiveButton(android.R.string.ok, (d, w) -> {
                    String s = input.getText().toString().trim();
                    if (s.isEmpty()) return;
                    BigDecimal q;
                    try { q = new BigDecimal(s); } catch (NumberFormatException e) { toast("Invalid number"); return; }
                    if (q.signum() < 0 || (!allowZero && q.signum() <= 0)) { toast("Invalid quantity"); return; }
                    try { cb.onNumber(q); } catch (RuntimeException e) { toast(e.getMessage()); }
                })
                .setNegativeButton(R.string.action_cancel, null)
                .show();
    }

    private void toast(String m) { Toast.makeText(this, m, Toast.LENGTH_SHORT).show(); }

    private class TxAdapter extends RecyclerView.Adapter<TxAdapter.VH> {
        @NonNull @Override
        public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_transaction, parent, false);
            return new VH(v);
        }

        @Override
        public void onBindViewHolder(@NonNull VH h, int position) {
            InventoryTransaction t = txs.get(position);
            h.type.setText(capitalise(t.transactionType.code.replace('_', ' ')) + " · " + fmt.format(new Date(t.createdAt)));
            h.reason.setText(t.reason == null ? "" : t.reason);
            boolean neg = t.quantityChange.signum() < 0;
            h.change.setText((neg ? "" : "+") + t.quantityChange.toPlainString());
            h.change.setTextColor(getResources().getColor(neg ? R.color.danger : R.color.success));
            h.balance.setText("= " + t.balanceAfter.toPlainString() + " " + t.unit);
        }

        @Override public int getItemCount() { return txs.size(); }

        private String capitalise(String s) { return s.isEmpty() ? s : s.substring(0, 1).toUpperCase() + s.substring(1); }

        class VH extends RecyclerView.ViewHolder {
            TextView type, reason, change, balance;
            VH(@NonNull View v) {
                super(v);
                type = v.findViewById(R.id.tx_type);
                reason = v.findViewById(R.id.tx_reason);
                change = v.findViewById(R.id.tx_change);
                balance = v.findViewById(R.id.tx_balance);
            }
        }
    }
}
