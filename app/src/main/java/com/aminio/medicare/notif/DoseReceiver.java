package com.aminio.medicare.notif;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

import com.aminio.medicare.MedicareApp;
import com.aminio.medicare.model.AppNotification;
import com.aminio.medicare.model.DoseEvent;
import com.aminio.medicare.model.Enums.DoseStatus;
import com.aminio.medicare.model.Enums.NotificationType;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * Fires when an exact dose alarm goes off. Posts the system notification and records
 * an idempotent in-app inbox entry. Also sweeps overdue doses for the profile.
 */
public class DoseReceiver extends BroadcastReceiver {

    public static final String EXTRA_DOSE_ID = "dose_id";

    @Override
    public void onReceive(Context context, Intent intent) {
        long doseId = intent.getLongExtra(EXTRA_DOSE_ID, 0);
        if (doseId == 0) return;
        List<DoseEvent> all = MedicareApp.get().services().doses()
                .listInRange(currentUserId(context), 0, Long.MAX_VALUE, false);
        DoseEvent dose = null;
        for (DoseEvent d : all) if (d.id == doseId) { dose = d; break; }
        if (dose == null || dose.status != DoseStatus.UPCOMING) return;

        boolean overdue = dose.scheduledAt < System.currentTimeMillis();
        NotificationHelper.showDoseReminder(context, dose, overdue);

        String time = new SimpleDateFormat("HH:mm", Locale.getDefault()).format(new Date(dose.scheduledAt));
        String name = dose.medicineName != null ? dose.medicineName : "medicine";
        MedicareApp.get().services().notifications().insert(
                dose.userId,
                overdue ? NotificationType.DOSE_OVERDUE : NotificationType.DOSE_DUE,
                overdue ? "Overdue: " + name : "Dose due: " + name,
                "Scheduled for " + time + ".",
                dose.medicineId, dose.id, "dose_due_" + dose.id);
    }

    private long currentUserId(Context ctx) {
        Long id = MedicareApp.get().services().session().currentUserId();
        return id == null ? -1 : id;
    }
}
