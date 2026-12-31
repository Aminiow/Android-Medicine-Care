package com.aminio.medicare.notif;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

import com.aminio.medicare.MedicareApp;
import com.aminio.medicare.model.DoseEvent;
import com.aminio.medicare.model.User;

/** Handles Taken / Skip action buttons posted from a dose notification. */
public class DoseActionReceiver extends BroadcastReceiver {

    public static final String TAKEN = "com.aminio.medicare.action.DOSE_TAKEN";
    public static final String SKIP = "com.aminio.medicare.action.DOSE_SKIP";
    public static final String EXTRA_DOSE_ID = "dose_id";

    @Override
    public void onReceive(Context context, Intent intent) {
        long doseId = intent.getLongExtra(EXTRA_DOSE_ID, 0);
        User user = MedicareApp.get().services().session().current();
        if (user == null || doseId == 0) return;

        DoseEvent dose = MedicareApp.get().services().doses().findById(user.id, doseId);
        if (dose == null) return;

        String action = intent.getAction();
        try {
            if (TAKEN.equals(action)) {
                MedicareApp.get().services().doses().markTaken(user, doseId, null, null, null, false);
            } else if (SKIP.equals(action)) {
                MedicareApp.get().services().doses().markSkipped(user, doseId, "Skipped from notification", null);
            }
        } catch (RuntimeException e) {
            // Constraint conflict / insufficient stock: leave the dose for in-app handling.
            return;
        }

        // Dismiss the notification and re-arm remaining reminders.
        context.getSystemService(android.app.NotificationManager.class)
                .cancel(NotificationHelper.notifId(doseId));
        Reminders.scheduleForUser(context, user.id);
    }
}
