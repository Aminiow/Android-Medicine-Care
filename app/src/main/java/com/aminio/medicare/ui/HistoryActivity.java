package com.aminio.medicare.ui;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.aminio.medicare.MedicareApp;
import com.aminio.medicare.R;
import com.aminio.medicare.model.DoseEvent;
import com.aminio.medicare.model.User;
import com.aminio.medicare.ui.widget.DoseAdapter;
import com.google.android.material.appbar.MaterialToolbar;

import java.util.ArrayList;
import java.util.List;

/** Chronological history of all acted + upcoming doses. */
public class HistoryActivity extends AppCompatActivity implements DoseAdapter.Listener {

    private final List<DoseEvent> data = new ArrayList<>();
    private DoseAdapter adapter;
    private User user;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_list);
        user = MedicareApp.get().services().session().current();
        MaterialToolbar tb = findViewById(R.id.toolbar);
        tb.setTitle(R.string.section_history);
        tb.setNavigationOnClickListener(v -> finish());

        RecyclerView list = findViewById(R.id.list);
        list.setLayoutManager(new LinearLayoutManager(this));
        adapter = new DoseAdapter(data, this, false);
        list.setAdapter(adapter);

        load();
    }

    private void load() {
        data.clear();
        data.addAll(MedicareApp.get().services().doses().list(user.id, null, null, null, null, null, 300, 0));
        adapter.notifyDataSetChanged();
        findViewById(R.id.empty).setVisibility(data.isEmpty() ? View.VISIBLE : View.GONE);
        ((TextView) findViewById(R.id.empty)).setText(R.string.empty_no_doses);
    }

    @Override public void onTaken(DoseEvent dose) { }
    @Override public void onSkip(DoseEvent dose) { }
    @Override public void onMore(DoseEvent dose) {
        startActivity(new Intent(this, DoseDetailActivity.class).putExtra("dose_id", dose.id));
    }
}
