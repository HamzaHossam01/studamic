package com.studamic.app.reminder;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

import com.studamic.app.widget.StudamicWidgetProvider;

/** Alarms do not survive a reboot or a clock change, so put them back. */
public class BootReceiver extends BroadcastReceiver {

    @Override
    public void onReceive(Context ctx, Intent intent) {
        try {
        ReminderScheduler.reschedule(ctx);
        EveningCheckScheduler.reschedule(ctx);
        StudamicWidgetProvider.refresh(ctx);
        } catch (Throwable failure) {
            com.studamic.app.util.CrashLog.record(ctx, failure);
        }
    }
}
