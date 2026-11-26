package tz.pharmrevise.app;

import android.app.AlarmManager;
import android.app.Notification;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.os.Build;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.Locale;

/**
 * Daily "Wow of the day" reminder: stores the chosen time and text, schedules the next alarm and posts the
 * notification. Compiled against API 23, so API 26+ notification channels are used via reflection.
 */
final class Reminders {
    static final String ACTION_REMIND = "tz.pharmrevise.app.REMIND";
    static final String EXTRA_ROUTE = "route";
    private static final String PREFS = "reminder";
    private static final String CHANNEL = "daily_lesson";
    private static final int FLAG_IMMUTABLE = 0x04000000; // PendingIntent.FLAG_IMMUTABLE (API 23)
    private static final String PERM_NOTIFY = "android.permission.POST_NOTIFICATIONS";

    private Reminders() {
    }

    static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    static void save(Context c, boolean enabled, int hour, int minute, String title, String body) {
        SharedPreferences.Editor e = prefs(c).edit();
        e.putBoolean("enabled", enabled).putInt("hour", hour).putInt("minute", minute);
        if (title != null) e.putString("title", title);
        if (body != null) e.putString("body", body);
        e.apply();
    }

    static void saveText(Context c, String title, String body) {
        prefs(c).edit().putString("title", title).putString("body", body).remove("textDate").apply();
    }

    /** Text for a reminder firing today vs on a later day (the app picks the item when opened). */
    static void saveTexts(Context c, String title, String todayBody, String nextBody, String date) {
        prefs(c).edit().putString("title", title).putString("body", todayBody)
                .putString("nextBody", nextBody).putString("textDate", date).apply();
    }

    private static String today() {
        return new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date());
    }

    static String statusJson(Context c) {
        SharedPreferences p = prefs(c);
        String perm = "granted";
        if (Build.VERSION.SDK_INT >= 33) {
            perm = c.checkSelfPermission(PERM_NOTIFY) == PackageManager.PERMISSION_GRANTED ? "granted" : "denied";
        }
        return "{\"enabled\":" + p.getBoolean("enabled", false) + ",\"h\":" + p.getInt("hour", 19)
                + ",\"m\":" + p.getInt("minute", 0) + ",\"permission\":\"" + perm + "\"}";
    }

    static boolean needsPermission(Context c) {
        return Build.VERSION.SDK_INT >= 33 && c.checkSelfPermission(PERM_NOTIFY) != PackageManager.PERMISSION_GRANTED;
    }

    static String permissionName() {
        return PERM_NOTIFY;
    }

    private static PendingIntent alarmIntent(Context c) {
        Intent i = new Intent(c, ReminderReceiver.class).setAction(ACTION_REMIND);
        return PendingIntent.getBroadcast(c, 1, i, PendingIntent.FLAG_UPDATE_CURRENT | FLAG_IMMUTABLE);
    }

    /** Schedules the next reminder at the saved time (today if still ahead, otherwise tomorrow). */
    static void schedule(Context c) {
        SharedPreferences p = prefs(c);
        AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
        if (am == null) return;
        PendingIntent pi = alarmIntent(c);
        am.cancel(pi);
        if (!p.getBoolean("enabled", false)) return;

        Calendar when = Calendar.getInstance();
        when.set(Calendar.HOUR_OF_DAY, p.getInt("hour", 19));
        when.set(Calendar.MINUTE, p.getInt("minute", 0));
        when.set(Calendar.SECOND, 0);
        when.set(Calendar.MILLISECOND, 0);
        if (when.getTimeInMillis() <= System.currentTimeMillis() + 30000) {
            when.add(Calendar.DAY_OF_YEAR, 1);
        }
        if (Build.VERSION.SDK_INT >= 23) {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, when.getTimeInMillis(), pi);
        } else {
            am.set(AlarmManager.RTC_WAKEUP, when.getTimeInMillis(), pi);
        }
    }

    static void cancel(Context c) {
        prefs(c).edit().putBoolean("enabled", false).apply();
        AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
        if (am != null) am.cancel(alarmIntent(c));
    }

    private static void ensureChannel(Context c, NotificationManager nm) {
        if (Build.VERSION.SDK_INT < 26) return;
        try {
            Class<?> chCls = Class.forName("android.app.NotificationChannel");
            Object ch = chCls.getConstructor(String.class, CharSequence.class, int.class)
                    .newInstance(CHANNEL, "Wow of the day reminders", 3 /* IMPORTANCE_DEFAULT */);
            chCls.getMethod("setDescription", String.class).invoke(ch, "Your daily PharmRevise wow");
            NotificationManager.class.getMethod("createNotificationChannel", chCls).invoke(nm, ch);
        } catch (Exception ignored) {
        }
    }

    /** Posts the reminder; tapping it opens today's lesson. */
    static void show(Context c, String title, String body) {
        NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm == null) return;
        ensureChannel(c, nm);
        SharedPreferences p = prefs(c);
        if (title == null) title = p.getString("title", "Your daily lesson is ready");
        if (body == null) {
            String date = p.getString("textDate", null);
            boolean sameDay = date == null || date.equals(today());
            body = sameDay ? p.getString("body", null) : p.getString("nextBody", p.getString("body", null));
            if (body == null) body = "Open PharmRevise TZ to discover something new today.";
        }

        Intent open = new Intent(c, MainActivity.class)
                .putExtra(EXTRA_ROUTE, "/daily")
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        PendingIntent content = PendingIntent.getActivity(c, 2, open, PendingIntent.FLAG_UPDATE_CURRENT | FLAG_IMMUTABLE);

        Notification.Builder b = new Notification.Builder(c)
                .setSmallIcon(R.drawable.ic_stat)
                .setContentTitle(title)
                .setContentText(body)
                .setStyle(new Notification.BigTextStyle().bigText(body))
                .setAutoCancel(true)
                .setContentIntent(content)
                .setColor(0xFF0E7C66)
                .setCategory(Notification.CATEGORY_REMINDER);
        if (Build.VERSION.SDK_INT >= 26) {
            try {
                Notification.Builder.class.getMethod("setChannelId", String.class).invoke(b, CHANNEL);
            } catch (Exception ignored) {
            }
        }
        nm.notify(1, b.build());
    }
}
