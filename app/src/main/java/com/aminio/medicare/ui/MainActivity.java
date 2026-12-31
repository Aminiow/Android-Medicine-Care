package com.aminio.medicare.ui;

import android.Manifest;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;

import com.aminio.medicare.MedicareApp;
import com.aminio.medicare.R;
import com.aminio.medicare.model.Medicine;
import com.aminio.medicare.model.Schedule;
import com.aminio.medicare.model.User;
import com.aminio.medicare.notif.Reminders;
import com.google.android.material.bottomnavigation.BottomNavigationView;

import java.util.List;

/**
 * Primary shell: bottom navigation hosting the five top-level sections. On entry it
 * ensures the rolling dose window is generated and reminders are armed for the profile.
 */
public class MainActivity extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        User u = MedicareApp.get().services().session().current();
        if (u == null) {
            startActivity(new android.content.Intent(this, LoginActivity.class)
                    .addFlags(android.content.Intent.FLAG_ACTIVITY_CLEAR_TOP));
            finish();
            return;
        }

        setContentView(R.layout.activity_main);
        BottomNavigationView nav = findViewById(R.id.bottom_nav);
        nav.setOnItemSelectedListener(item -> {
            Fragment target = fragmentFor(item.getItemId());
            if (target == null) return false;
            getSupportFragmentManager().beginTransaction()
                    .setCustomAnimations(R.anim.fragment_fade_enter, R.anim.fragment_fade_exit)
                    .replace(R.id.fragment_container, target)
                    .commit();
            return true;
        });
        if (savedInstanceState == null) nav.setSelectedItemId(R.id.nav_dashboard);

        requestNotificationPermission();
        regenerateAndArm(u);
    }

    private void regenerateAndArm(User u) {
        // Generate the rolling window for all active schedules, then arm alarms.
        List<Schedule> schedules = services().schedules().listActiveForGeneration(u.id);
        for (Schedule s : schedules) {
            Medicine m = services().medicines().findById(s.medicineId);
            services().engine().generateForSchedule(s, m);
        }
        Reminders.scheduleForUser(this, u.id);
    }

    private void requestNotificationPermission() {
        if (Build.VERSION.SDK_INT >= 33
                && ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this,
                    new String[]{Manifest.permission.POST_NOTIFICATIONS}, 1001);
        }
    }

    private com.aminio.medicare.Services services() { return MedicareApp.get().services(); }

    private Fragment fragmentFor(int id) {
        if (id == R.id.nav_dashboard) return new DashboardFragment();
        if (id == R.id.nav_medicines) return new MedicinesFragment();
        if (id == R.id.nav_calendar) return new CalendarFragment();
        if (id == R.id.nav_inventory) return new InventoryFragment();
        if (id == R.id.nav_more) return new MoreFragment();
        return null;
    }
}
