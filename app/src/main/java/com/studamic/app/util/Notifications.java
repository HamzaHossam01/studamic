package com.studamic.app.util;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;

import androidx.core.app.NotificationCompat;

import com.studamic.app.MainActivity;
import com.studamic.app.R;

/** Every notification channel and one-shot notification the app posts lives here. */
public final class Notifications {

    public static final String CHANNEL_TIMER = "timer";
    public static final String CHANNEL_ALERTS = "alerts";
    public static final String CHANNEL_REMINDERS = "reminders";
    public static final String CHANNEL_GOAL = "goal";

    public static final int ID_TIMER = 42;
    public static final int ID_ALERT = 43;
    public static final int ID_REMINDER = 44;
    public static final int ID_GOAL = 45;
    public static final int ID_EXAM_TOMORROW = 46;
    public static final int ID_EXAM_SOON = 47;
    public static final int ID_EXAM_WEEK = 48;
    public static final int ID_STREAK = 49;
    public static final int ID_BACKUP = 50;
    public static final int ID_WEEKLY = 51;

    private Notifications() {
    }

    public static void ensureChannels(Context ctx) {
        NotificationManager nm = (NotificationManager) ctx.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm == null) {
            return;
        }
        create(ctx, nm, CHANNEL_TIMER, R.string.notif_channel_timer, R.string.notif_channel_timer_desc,
                NotificationManager.IMPORTANCE_LOW);
        create(ctx, nm, CHANNEL_ALERTS, R.string.notif_channel_alerts, R.string.notif_channel_alerts_desc,
                NotificationManager.IMPORTANCE_DEFAULT);
        create(ctx, nm, CHANNEL_REMINDERS, R.string.notif_channel_reminders, R.string.notif_channel_reminders_desc,
                NotificationManager.IMPORTANCE_DEFAULT);
        create(ctx, nm, CHANNEL_GOAL, R.string.notif_channel_goal, R.string.notif_channel_goal_desc,
                NotificationManager.IMPORTANCE_DEFAULT);
    }

    private static void create(Context ctx, NotificationManager nm, String id, int nameRes, int descRes,
                               int importance) {
        if (android.os.Build.VERSION.SDK_INT < 26) {
            return; // channels arrived in Android 8
        }
        NotificationChannel channel = new NotificationChannel(id, ctx.getString(nameRes), importance);
        channel.setDescription(ctx.getString(descRes));
        channel.setShowBadge(false);
        nm.createNotificationChannel(channel);
    }

    public static PendingIntent openApp(Context ctx) {
        Intent i = new Intent(ctx, MainActivity.class);
        i.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        return PendingIntent.getActivity(ctx, 0, i,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    public static void post(Context ctx, int id, String channel, String title, String text) {
        if (!Perms.notifications(ctx)) {
            return;
        }
        Notification n = new NotificationCompat.Builder(ctx, channel)
                .setSmallIcon(R.drawable.ic_notification)
                .setContentTitle(title)
                .setContentText(text)
                .setStyle(new NotificationCompat.BigTextStyle().bigText(text))
                .setAutoCancel(true)
                .setContentIntent(openApp(ctx))
                .build();
        NotificationManager nm = (NotificationManager) ctx.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm != null) {
            nm.notify(id, n);
        }
    }
}
