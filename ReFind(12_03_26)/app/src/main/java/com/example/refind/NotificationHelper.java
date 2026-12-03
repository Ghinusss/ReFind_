package com.example.refind;

import android.annotation.SuppressLint;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.os.Build;

import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;
import androidx.core.app.TaskStackBuilder;

/**
 * NOTIFICATIONS: shows the phone's status-bar notification when someone claims your item
 * (or when your claim is approved / rejected). Tapping it opens that report's details,
 * where the poster can approve or reject. Back from there goes to the Home screen.
 */
final class NotificationHelper {
    static final String CHANNEL_ID = "refind_claims";
    private NotificationHelper() { }

    /** Android 8+ needs a notification channel. Called once from ReFindApp. */
    static void createChannel(Context c) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel ch = new NotificationChannel(CHANNEL_ID, "Claims",
                    NotificationManager.IMPORTANCE_HIGH);
            ch.setDescription("Someone claims your item, or a decision on your claim");
            NotificationManager nm = c.getSystemService(NotificationManager.class);
            if (nm != null) nm.createNotificationChannel(ch);
        }
    }

    @SuppressLint("MissingPermission")
    static void show(Context c, int notifId, String title, String text, String reportId) {
        NotificationManagerCompat nm = NotificationManagerCompat.from(c);
        if (!nm.areNotificationsEnabled()) return;   // user denied the permission: red dots still work

        // INTENT (explicit + extra) inside a PendingIntent: tapping the notification opens the report
        Intent open = new Intent(c, ItemDetailActivity.class).putExtra(ItemDetailActivity.EXTRA_ID, reportId);
        PendingIntent pi = TaskStackBuilder.create(c).addNextIntentWithParentStack(open)
                .getPendingIntent(notifId, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        NotificationCompat.Builder b = new NotificationCompat.Builder(c, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_notification)
                .setContentTitle(title)
                .setContentText(text)
                .setStyle(new NotificationCompat.BigTextStyle().bigText(text))
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setAutoCancel(true)
                .setContentIntent(pi);
        try { nm.notify(notifId, b.build()); } catch (SecurityException ignored) { }
    }

    static void cancel(Context c, int notifId) {
        NotificationManagerCompat.from(c).cancel(notifId);
    }

    static void cancelAll(Context c) {
        NotificationManagerCompat.from(c).cancelAll();
    }
}