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
import com.aminio.medicare.model.DoseEvent;
import com.aminio.medicare.model.User;
import com.aminio.medicare.ui.widget.DoseActions;
import com.aminio.medicare.ui.widget.DoseAdapter;

import java.util.ArrayList;
import java.util.List;

public class DashboardFragment extends BaseFragment implements DoseAdapter.Listener {

    private DoseAdapter todayAdapter, upcomingAdapter;
    private final List<DoseEvent> todayList = new ArrayList<>();
    private final List<DoseEvent> upcomingList = new ArrayList<>();

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_dashboard, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        RecyclerView today = view.findViewById(R.id.today_list);
        RecyclerView upcoming = view.findViewById(R.id.upcoming_list);
        today.setLayoutManager(new LinearLayoutManager(requireContext()));
        upcoming.setLayoutManager(new LinearLayoutManager(requireContext()));
        todayAdapter = new DoseAdapter(todayList, this, true);
        upcomingAdapter = new DoseAdapter(upcomingList, this, false);
        today.setAdapter(todayAdapter);
        upcoming.setAdapter(upcomingAdapter);
    }

    @Override
    public void onResume() {
        super.onResume();
        bind();
    }

    private void bind() {
        User u = currentUser();
        if (u == null || getView() == null) return;
        View v = getView();

        ((TextView) v.findViewById(R.id.greeting)).setText(greeting(u));
        ((TextView) v.findViewById(R.id.subtitle)).setText(u.timezone);

        List<DoseEvent> today = services().doses().getToday(u);
        todayList.clear();
        todayList.addAll(today);
        todayAdapter.notifyDataSetChanged();
        v.findViewById(R.id.today_empty).setVisibility(today.isEmpty() ? View.VISIBLE : View.GONE);

        List<DoseEvent> upcoming = services().doses().getUpcoming(u, 7);
        upcomingList.clear();
        upcomingList.addAll(upcoming);
        upcomingAdapter.notifyDataSetChanged();

        int due = 0, taken = 0;
        for (DoseEvent d : today) {
            if (d.status == com.aminio.medicare.model.Enums.DoseStatus.TAKEN) taken++;
            else if (d.status == com.aminio.medicare.model.Enums.DoseStatus.UPCOMING) due++;
        }
        setStat(v, R.id.stat_due, String.valueOf(due), "Due today");
        setStat(v, R.id.stat_taken, String.valueOf(taken), "Taken");
        int low = services().inventory().listLowStock(u.id).size()
                + services().inventory().listOutOfStock(u.id).size();
        setStat(v, R.id.stat_low, String.valueOf(low), "Low stock");
    }

    private void setStat(View root, int includeId, String value, String label) {
        View card = root.findViewById(includeId);
        ((TextView) card.findViewById(R.id.stat_value)).setText(value);
        ((TextView) card.findViewById(R.id.stat_label)).setText(label);
    }

    private String greeting(User u) {
        int h = java.time.LocalTime.now().getHour();
        String part = h < 12 ? "Good morning" : h < 18 ? "Good afternoon" : "Good evening";
        String nm = u.firstName == null || u.firstName.isEmpty() ? u.displayName() : u.firstName;
        return part + ", " + nm;
    }

    @Override public void onTaken(DoseEvent dose) {
        DoseActions.taken(requireContext(), currentUser(), dose, this::rebind);
    }
    @Override public void onSkip(DoseEvent dose) {
        DoseActions.skip(requireContext(), currentUser(), dose, this::rebind);
    }
    @Override public void onMore(DoseEvent dose) {
        startActivity(new Intent(requireContext(), DoseDetailActivity.class)
                .putExtra("dose_id", dose.id));
    }

    private void rebind() { if (isAdded()) bind(); }
}
