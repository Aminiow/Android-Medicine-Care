package com.aminio.medicare.notif;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;

import com.aminio.medicare.MedicareApp;
import com.aminio.medicare.model.DoseEvent;
import com.aminio.medicare.model.User;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Arms exact alarms for upcoming doses via {@link AlarmManager}. Kept as a rolling
 * window: on each call we cancel previously-armed dose alarms and re-arm from the
 * current set of UPCOMING doses. Delivery is best-effort (the OS may deny exact
 * alarms); the in-app inbox is the durable record.
 */
public final class Reminders {
    private Reminders() {}

    private static final String PREFS = "reminders";
    private static final String KEY_ARMED = "armed_dose_ids_";
    private static final int WINDOW_DAYS = 14;

    public static void scheduleForUser(Context ctx, long userId) {
        NotificationHelper.ensureChannels(ctx);
        User u = MedicareApp.get().services().users().findById(userId);
        if (u == null) return;

        AlarmManager am = (AlarmManager) ctx.getSystemService(Context.ALARM_SERVICE);
        SharedPreferences prefs = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE);

        // Cancel previously armed alarms for this profile.
        Set<String> previouslyArmed = prefs.getStringSet(KEY_ARMED + userId, new HashSet<>());
        for (String idStr : previouslyArmed) {
            long doseId = Long.parseLong(idStr);
            am.cancel(pendingFor(ctx, doseId));
        }

        // Regenerate the rolling window, then arm alarms for upcoming doses.
        try {
            List<User> ignored = null;
            for (com.aminio.medicare.model.Schedule s : MedicareApp.get().services().schedules().listActiveForGeneration(userId)) {
                com.aminio.medicare.model.Medicine med = MedicareApp.get().services().medicines().findById(s.medicineId);
                MedicareApp.get().services().engine().generateForSchedule(s, med, WINDOW_DAYS, System.currentTimeMillis());
            }
        } catch (RuntimeException ignore) { }

        Set<String> nowArmed = new HashSet<>();
        long now = System.currentTimeMillis();
        List<DoseEvent> upcoming = MedicareApp.get().services().doses().getUpcoming(u, WINDOW_DAYS);
        for (DoseEvent d : upcoming) {
            if (d.scheduledAt <= now) continue;
            armExact(am, d, now);
            nowArmed.add(String.valueOf(d.id));
        }
        prefs.edit().putStringSet(KEY_ARMED + userId, nowArmed).apply();
    }

    private static void armExact(AlarmManager am, DoseEvent d, long now) {
        PendingIntent pi = pendingFor(amContext(), d.id);
        long triggerAt = d.scheduledAt;
        try {
            am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi);
        } catch (SecurityException e) {
            // Exact alarms denied — fall back to an inexact window.
            am.setWindow(AlarmManager.RTC_WAKEUP, triggerAt, 15 * 60_000L, pi);
        }
    }

    private static Context amContext() { return MedicareApp.get(); }

    private static PendingIntent pendingFor(Context ctx, long doseId) {
        Intent i = new Intent(ctx, DoseReceiver.class)
                .setAction("com.aminio.medicare.DOSE_" + doseId)
                .putExtra(DoseReceiver.EXTRA_DOSE_ID, doseId);
        return PendingIntent.getBroadcast(ctx, (int) (doseId % 100000), i,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }
}
