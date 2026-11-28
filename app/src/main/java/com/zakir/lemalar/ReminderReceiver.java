package com.zakir.lemalar;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.os.Build;

public class ReminderReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context c, Intent intent) {
        NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
        if (Build.VERSION.SDK_INT >= 26) {
            nm.createNotificationChannel(new NotificationChannel("ders", "Ders hatırlatması", NotificationManager.IMPORTANCE_HIGH));
        }
        PendingIntent open = PendingIntent.getActivity(c, 0, new Intent(c, MainActivity.class),
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        Notification.Builder b = Build.VERSION.SDK_INT >= 26 ? new Notification.Builder(c, "ders") : new Notification.Builder(c);
        b.setSmallIcon(android.R.drawable.ic_menu_agenda)
                .setColor(Color.parseColor("#6B1D2F"))
                .setContentTitle("Risale-i Nur dersi")
                .setContentText("Haftanın ders listesini WhatsApp grubuna gönderme zamanı.")
                .setContentIntent(open)
                .setAutoCancel(true);
        try { nm.notify(1, b.build()); } catch (SecurityException ignored) {}
        Reminder.schedule(c);
    }
}
