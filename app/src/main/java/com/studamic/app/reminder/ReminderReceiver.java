package com.studamic.app.reminder;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

import com.studamic.app.R;
import com.studamic.app.util.Notifications;

public class ReminderReceiver extends BroadcastReceiver {

    public static final String ACTION_REMIND = "com.studamic.app.action.REMIND";

    @Override
    public void onReceive(Context ctx, Intent intent) {
        try {
        Notifications.ensureChannels(ctx);
        Notifications.post(ctx, Notifications.ID_REMINDER, Notifications.CHANNEL_REMINDERS,
                ctx.getString(R.string.notif_reminder_title),
                ctx.getString(R.string.notif_reminder_text));
        ReminderScheduler.reschedule(ctx);
        } catch (Throwable failure) {
            com.studamic.app.util.CrashLog.record(ctx, failure);
        }
    }
}
