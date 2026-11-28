package com.zakir.lemalar;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.os.Build;

import java.util.Calendar;

/** Weekly reminder: one inexact alarm, re-armed every time it fires. */
final class Reminder {
    private static final String P = "reminder";

    static void save(Context c, boolean on, int day, int hour, int minute) {
        c.getSharedPreferences(P, 0).edit()
                .putBoolean("on", on).putInt("day", day).putInt("hour", hour).putInt("minute", minute)
                .putBoolean("set", true).apply();
        schedule(c);
    }

    static void ensureScheduled(Context c) {
        SharedPreferences p = c.getSharedPreferences(P, 0);
        if (!p.getBoolean("set", false)) {
            // Default: Saturday 20:00, as agreed for the study group.
            p.edit().putBoolean("on", true).putInt("day", 6).putInt("hour", 20).putInt("minute", 0)
                    .putBoolean("set", true).apply();
        }
        schedule(c);
    }

    static void schedule(Context c) {
        SharedPreferences p = c.getSharedPreferences(P, 0);
        AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
        PendingIntent pi = PendingIntent.getBroadcast(c, 7, new Intent(c, ReminderReceiver.class),
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        am.cancel(pi);
        if (!p.getBoolean("on", true)) return;
        Calendar now = Calendar.getInstance();
        Calendar t = Calendar.getInstance();
        t.set(Calendar.HOUR_OF_DAY, p.getInt("hour", 20));
        t.set(Calendar.MINUTE, p.getInt("minute", 0));
        t.set(Calendar.SECOND, 0);
        t.set(Calendar.MILLISECOND, 0);
        int want = p.getInt("day", 6) + 1; // JS 0=Sunday -> Calendar 1=Sunday
        int add = (want - t.get(Calendar.DAY_OF_WEEK) + 7) % 7;
        t.add(Calendar.DAY_OF_MONTH, add);
        if (!t.after(now)) t.add(Calendar.DAY_OF_MONTH, 7);
        am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, t.getTimeInMillis(), pi);
    }

    static void notifyUpdate(Context c, String tag) {
        SharedPreferences p = c.getSharedPreferences(P, 0);
        if (tag.equals(p.getString("notifiedTag", ""))) return;
        p.edit().putString("notifiedTag", tag).apply();
        NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
        if (Build.VERSION.SDK_INT >= 26) {
            nm.createNotificationChannel(new NotificationChannel("guncelleme", "Uygulama güncellemesi", NotificationManager.IMPORTANCE_DEFAULT));
        }
        PendingIntent open = PendingIntent.getActivity(c, 1, new Intent(c, MainActivity.class),
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        Notification.Builder b = Build.VERSION.SDK_INT >= 26 ? new Notification.Builder(c, "guncelleme") : new Notification.Builder(c);
        b.setSmallIcon(android.R.drawable.stat_sys_download_done)
                .setContentTitle("Lem'alar Dersi güncellemesi")
                .setContentText("Yeni sürüm hazır (" + tag + "). Uygulamayı açıp Güncelle'ye dokun.")
                .setContentIntent(open).setAutoCancel(true);
        try { nm.notify(2, b.build()); } catch (SecurityException ignored) {}
    }
}
