package com.aminio.medicare.notif;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.os.Build;

import androidx.core.app.NotificationCompat;

import com.aminio.medicare.R;
import com.aminio.medicare.model.DoseEvent;
import com.aminio.medicare.ui.MainActivity;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/** Builds and posts dose notifications with Taken / Skip / Open actions. */
public final class NotificationHelper {
    private NotificationHelper() {}

    public static final String CHANNEL_REMINDERS = "reminders";
    public static final String CHANNEL_CRITICAL = "critical";

    public static void ensureChannels(Context ctx) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return;
        NotificationManager nm = ctx.getSystemService(NotificationManager.class);
        NotificationChannel reminders = new NotificationChannel(CHANNEL_REMINDERS,
                "Dose reminders", NotificationManager.IMPORTANCE_HIGH);
        reminders.setDescription("Upcoming and due doses");
        NotificationChannel critical = new NotificationChannel(CHANNEL_CRITICAL,
                "Important alerts", NotificationManager.IMPORTANCE_HIGH);
        critical.setDescription("Overdue doses and low stock");
        nm.createNotificationChannel(reminders);
        nm.createNotificationChannel(critical);
    }

    /** Notification id is derived from the dose id so updates replace in place. */
    public static int notifId(long doseId) { return (int) (1000 + (doseId % 100000)); }

    public static void showDoseReminder(Context ctx, DoseEvent dose, boolean overdue) {
        ensureChannels(ctx);
        String time = new SimpleDateFormat("HH:mm", Locale.getDefault()).format(new Date(dose.scheduledAt));
        String name = dose.medicineName != null ? dose.medicineName : "your medicine";
        String title = overdue ? "Overdue: " + name : "Time to take " + name;
        String body = overdue ? "Scheduled for " + time + ". Record what you did."
                : name + " is due at " + time;

        NotificationCompat.Builder b = new NotificationCompat.Builder(ctx,
                overdue ? CHANNEL_CRITICAL : CHANNEL_REMINDERS)
                .setSmallIcon(R.drawable.ic_nav_pill)
                .setContentTitle(title)
                .setContentText(body)
                .setStyle(new NotificationCompat.BigTextStyle().bigText(body))
                .setAutoCancel(true)
                .setContentIntent(openIntent(ctx, dose))
                .addAction(0, "Taken", actionIntent(ctx, dose.id, DoseActionReceiver.TAKEN))
                .addAction(0, "Skip", actionIntent(ctx, dose.id, DoseActionReceiver.SKIP));

        if (overdue) b.setPriority(NotificationCompat.PRIORITY_HIGH);

        try {
            ctx.getSystemService(NotificationManager.class).notify(notifId(dose.id), b.build());
        } catch (SecurityException ignore) {
            // POST_NOTIFICATIONS not granted yet; the in-app inbox still records it.
        }
    }

    public static void showGeneric(Context ctx, String title, String body, boolean critical) {
        ensureChannels(ctx);
        NotificationCompat.Builder b = new NotificationCompat.Builder(ctx,
                critical ? CHANNEL_CRITICAL : CHANNEL_REMINDERS)
                .setSmallIcon(R.drawable.ic_nav_pill)
                .setContentTitle(title)
                .setContentText(body)
                .setStyle(new NotificationCompat.BigTextStyle().bigText(body))
                .setAutoCancel(true)
                .setContentIntent(PendingIntent.getActivity(ctx, 0,
                        new Intent(ctx, MainActivity.class), pendingFlags()));
        try {
            ctx.getSystemService(NotificationManager.class).notify((int) (System.currentTimeMillis() % 100000), b.build());
        } catch (SecurityException ignore) { }
    }

    private static PendingIntent openIntent(Context ctx, DoseEvent dose) {
        Intent i = new Intent(ctx, com.aminio.medicare.ui.DoseDetailActivity.class)
                .putExtra("dose_id", dose.id);
        return PendingIntent.getActivity(ctx, (int) dose.id, i, pendingFlags());
    }

    private static PendingIntent actionIntent(Context ctx, long doseId, String action) {
        Intent i = new Intent(ctx, DoseActionReceiver.class)
                .setAction(action)
                .putExtra(DoseActionReceiver.EXTRA_DOSE_ID, doseId);
        return PendingIntent.getBroadcast(ctx, (int) (doseId * 3 + action.hashCode()), i, pendingFlags());
    }

    private static int pendingFlags() {
        return PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE;
    }
}
