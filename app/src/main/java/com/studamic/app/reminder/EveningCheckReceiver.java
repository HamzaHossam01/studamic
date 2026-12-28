package com.studamic.app.reminder;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** The eight o'clock alarm: say what needs saying, then set tomorrow's. */
public class EveningCheckReceiver extends BroadcastReceiver {

    public static final String ACTION_EVENING = "com.studamic.app.action.EVENING";

    @Override
    public void onReceive(Context ctx, Intent intent) {
        try {
            EveningCheck.run(ctx);
        } catch (Throwable failure) {
            com.studamic.app.util.CrashLog.record(ctx, failure);
        }
        try {
            EveningCheckScheduler.reschedule(ctx);
        } catch (Throwable failure) {
            com.studamic.app.util.CrashLog.record(ctx, failure);
        }
    }
}
