package com.pmdeveloper.qmed;

import android.app.AlarmManager;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.os.Build;

import java.util.Calendar;

/**
 * Local inexact repeating medication slot alarms (08:00, 12:00, 18:00, 21:00) without exact alarm restrictions.
 */
public final class MedReminderHelper {
    public static final String CHANNEL_ID = "qmed_dose_reminders";
    private static final String PREFS = "qmed_reminder_prefs";
    private static final String KEY_ENABLED = "reminders_enabled";

    private static final int[] SLOT_HOURS = { 8, 12, 18, 21 };
    private static final String[] SLOT_KEYS = {
            MedModels.SLOT_MORNING, MedModels.SLOT_NOON, MedModels.SLOT_EVENING, MedModels.SLOT_BEDTIME
    };

    private MedReminderHelper() {}

    public static boolean isEnabled(Context ctx) {
        return ctx != null && ctx.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(KEY_ENABLED, false);
    }

    public static void setEnabled(Context ctx, boolean enabled) {
        if (ctx == null) return;
        ctx.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .edit().putBoolean(KEY_ENABLED, enabled).apply();
        if (enabled) scheduleAll(ctx);
        else cancelAll(ctx);
    }

    public static void ensureChannel(Context ctx) {
        if (Build.VERSION.SDK_INT >= 26) {
            NotificationManager nm = (NotificationManager) ctx.getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm != null) {
                NotificationChannel ch = new NotificationChannel(CHANNEL_ID, "QMed Dose Reminders", NotificationManager.IMPORTANCE_HIGH);
                ch.setDescription("Offline pill reminder notifications");
                nm.createNotificationChannel(ch);
            }
        }
    }

    public static void scheduleAll(Context ctx) {
        ensureChannel(ctx);
        AlarmManager am = (AlarmManager) ctx.getSystemService(Context.ALARM_SERVICE);
        if (am == null) return;
        for (int i = 0; i < SLOT_HOURS.length; i++) {
            Calendar cal = Calendar.getInstance();
            cal.set(Calendar.HOUR_OF_DAY, SLOT_HOURS[i]);
            cal.set(Calendar.MINUTE, 0);
            cal.set(Calendar.SECOND, 0);
            if (cal.getTimeInMillis() <= System.currentTimeMillis()) {
                cal.add(Calendar.DAY_OF_YEAR, 1);
            }
            PendingIntent pi = slotPendingIntent(ctx, i, SLOT_KEYS[i]);
            am.setInexactRepeating(AlarmManager.RTC_WAKEUP, cal.getTimeInMillis(), AlarmManager.INTERVAL_DAY, pi);
        }
    }

    public static void cancelAll(Context ctx) {
        AlarmManager am = (AlarmManager) ctx.getSystemService(Context.ALARM_SERVICE);
        if (am == null) return;
        for (int i = 0; i < SLOT_HOURS.length; i++) {
            am.cancel(slotPendingIntent(ctx, i, SLOT_KEYS[i]));
        }
    }

    private static PendingIntent slotPendingIntent(Context ctx, int idx, String slotKey) {
        Intent it = new Intent(ctx, MedReminderReceiver.class).putExtra("slot", slotKey);
        int flags = PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE;
        return PendingIntent.getBroadcast(ctx, 2100 + idx, it, flags);
    }
}
