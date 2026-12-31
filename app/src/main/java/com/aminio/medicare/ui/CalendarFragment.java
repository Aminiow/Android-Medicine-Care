package com.aminio.medicare.ui;

import android.graphics.Color;
import android.os.Bundle;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.GridLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.aminio.medicare.R;
import com.aminio.medicare.model.DoseEvent;
import com.aminio.medicare.model.User;
import com.aminio.medicare.ui.widget.DoseActions;
import com.aminio.medicare.ui.widget.DoseAdapter;

import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;

public class CalendarFragment extends BaseFragment implements DoseAdapter.Listener {

    private YearMonth month = YearMonth.now();
    private LocalDate selected = LocalDate.now();

    private GridLayout grid;
    private TextView monthLabel, selectedLabel;
    private RecyclerView agenda;
    private DoseAdapter agendaAdapter;
    private final List<DoseEvent> agendaList = new ArrayList<>();
    private ZoneId tz;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_calendar, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        User u = currentUser();
        tz = u == null ? ZoneId.systemDefault() : zone(u);

        grid = view.findViewById(R.id.cal_grid);
        monthLabel = view.findViewById(R.id.cal_month);
        selectedLabel = view.findViewById(R.id.cal_selected);
        agenda = view.findViewById(R.id.cal_agenda);
        agenda.setLayoutManager(new LinearLayoutManager(requireContext()));
        agendaAdapter = new DoseAdapter(agendaList, this, true);
        agenda.setAdapter(agendaAdapter);

        buildWeekHeader(view.findViewById(R.id.cal_week_header));
        view.findViewById(R.id.cal_prev).setOnClickListener(v -> { month = month.minusMonths(1); render(); });
        view.findViewById(R.id.cal_next).setOnClickListener(v -> { month = month.plusMonths(1); render(); });
    }

    @Override
    public void onResume() {
        super.onResume();
        render();
    }

    private void render() {
        if (getView() == null) return;
        monthLabel.setText(month.getMonth().getDisplayName(
                java.time.format.TextStyle.FULL, java.util.Locale.getDefault()) + " " + month.getYear());
        buildGrid();
        renderAgenda();
    }

    private void buildGrid() {
        grid.removeAllViews();
        LocalDate first = month.atDay(1);
        // Monday-first offset (Java DayOfWeek MONDAY=1)
        int lead = first.getDayOfWeek().getValue() - 1;
        LocalDate cursor = first.minusDays(lead);
        int totalCells = lead + month.lengthOfMonth();
        int cells = (int) Math.ceil(totalCells / 7.0) * 7;

        LayoutInflater inflater = LayoutInflater.from(requireContext());
        for (int i = 0; i < cells; i++) {
            View cell = inflater.inflate(R.layout.item_calendar_day, grid, false);
            GridLayout.LayoutParams lp = new GridLayout.LayoutParams();
            lp.width = 0;
            lp.columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f);
            lp.rowSpec = GridLayout.spec(i / 7);
            cell.setLayoutParams(lp);

            TextView num = cell.findViewById(R.id.day_num);
            View dot = cell.findViewById(R.id.day_dot);
            final LocalDate day = cursor;
            boolean inMonth = YearMonth.from(day).equals(month);
            num.setText(String.valueOf(day.getDayOfMonth()));
            num.setTextColor(inMonth ? ContextCompat.getColor(requireContext(), R.color.on_surface)
                    : ContextCompat.getColor(requireContext(), R.color.navy_300));

            if (inMonth && hasDoses(day)) dot.setVisibility(View.VISIBLE);
            if (day.equals(LocalDate.now(tz))) {
                num.setBackgroundResource(R.drawable.bg_circle_primary);
                num.setTextColor(Color.WHITE);
            } else if (day.equals(selected)) {
                num.setTextColor(ContextCompat.getColor(requireContext(), R.color.teal_600));
            }
            if (inMonth) cell.setOnClickListener(v -> { selected = day; renderAgenda(); buildGrid(); });
            grid.addView(cell);
            cursor = cursor.plusDays(1);
        }
    }

    private void renderAgenda() {
        if (agendaAdapter == null) return;
        selectedLabel.setText(selected.getDayOfWeek().getDisplayName(
                java.time.format.TextStyle.FULL, java.util.Locale.getDefault()) + " " + selected.getDayOfMonth());
        long start = selected.atStartOfDay(tz).toInstant().toEpochMilli();
        long end = selected.plusDays(1).atStartOfDay(tz).toInstant().toEpochMilli();
        User u = currentUser();
        agendaList.clear();
        if (u != null) agendaList.addAll(services().doses().listInRange(u.id, start, end, true));
        agendaAdapter.notifyDataSetChanged();
    }

    private boolean hasDoses(LocalDate day) {
        User u = currentUser();
        if (u == null) return false;
        long start = day.atStartOfDay(tz).toInstant().toEpochMilli();
        long end = day.plusDays(1).atStartOfDay(tz).toInstant().toEpochMilli();
        return !services().doses().listInRange(u.id, start, end, true).isEmpty();
    }

    private void buildWeekHeader(GridLayout header) {
        String[] days = {"Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun"};
        LayoutInflater inflater = LayoutInflater.from(requireContext());
        for (int i = 0; i < 7; i++) {
            TextView tv = (TextView) inflater.inflate(R.layout.item_weekday_label, header, false);
            GridLayout.LayoutParams lp = new GridLayout.LayoutParams();
            lp.width = 0;
            lp.columnSpec = GridLayout.spec(i, 1f);
            tv.setLayoutParams(lp);
            tv.setText(days[i]);
            tv.setGravity(Gravity.CENTER);
            header.addView(tv);
        }
    }

    private static ZoneId zone(User u) {
        try { return ZoneId.of(u.timezone == null ? "UTC" : u.timezone); }
        catch (Exception e) { return ZoneId.systemDefault(); }
    }

    @Override public void onTaken(DoseEvent dose) { DoseActions.taken(requireContext(), currentUser(), dose, this::renderAgenda); }
    @Override public void onSkip(DoseEvent dose) { DoseActions.skip(requireContext(), currentUser(), dose, this::renderAgenda); }
    @Override public void onMore(DoseEvent dose) {
        startActivity(new android.content.Intent(requireContext(), DoseDetailActivity.class).putExtra("dose_id", dose.id));
    }
}
