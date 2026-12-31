package com.aminio.medicare.notif;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

import com.aminio.medicare.MedicareApp;
import com.aminio.medicare.model.User;

/** Re-arms dose alarms after boot, app update, or a time/timezone change. */
public class BootReceiver extends BroadcastReceiver {

    @Override
    public void onReceive(Context context, Intent intent) {
        // Regenerate + re-arm for every profile that has schedules.
        for (User u : MedicareApp.get().services().users().listAll()) {
            Reminders.scheduleForUser(context, u.id);
        }
    }
}
