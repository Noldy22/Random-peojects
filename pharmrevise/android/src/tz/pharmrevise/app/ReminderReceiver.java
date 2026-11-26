package tz.pharmrevise.app;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** Fires the daily reminder and re-arms it; also restores the alarm after a reboot or app update. */
public class ReminderReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        String action = intent.getAction();
        if (Reminders.ACTION_REMIND.equals(action)) {
            if (Reminders.prefs(context).getBoolean("enabled", false)) {
                Reminders.show(context, null, null);
            }
        }
        // Boot, package replaced or after firing: schedule the next one.
        Reminders.schedule(context);
    }
}
