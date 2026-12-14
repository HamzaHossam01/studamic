package com.studamic.app.update;

import android.app.Activity;
import android.content.Context;
import android.content.DialogInterface;

import androidx.appcompat.app.AlertDialog;

import com.studamic.app.R;
import com.studamic.app.data.Prefs;
import com.studamic.app.util.Notifications;

/**
 * A gentle reminder, at most once a week, that a newer copy may be out. It never downloads
 * anything: pressing the button only opens the update check he already has.
 */
public final class UpdateNudge {

    private static final long WEEK = 7L * 24L * 60L * 60L * 1000L;
    private static final int NOTIFICATION_ID = 4310;

    private UpdateNudge() {
    }

    /** True only when a week has passed since the last check and since the last nudge. */
    public static boolean due(Context ctx) {
        Prefs prefs = new Prefs(ctx);
        if (!prefs.updateReminderOn()) {
            return false;
        }
        // never while a session is running: that is the one moment he asked us not to interrupt
        if (com.studamic.app.timer.TimerEngine.get(ctx).isRunning()) {
            return false;
        }
        long now = System.currentTimeMillis();
        if (now - prefs.updateReminderShownAt() < WEEK) {
            return false;
        }
        long checked = prefs.updateCheckedAt();
        return checked == 0L || now - checked >= WEEK;
    }

    /** The in-app prompt: dismissible, one button that opens the check, nothing automatic. */
    public static void prompt(final Activity activity) {
        if (activity == null || activity.isFinishing() || activity.isDestroyed() || !due(activity)) {
            return;
        }
        new Prefs(activity).setUpdateReminderShownAt(System.currentTimeMillis());
        new AlertDialog.Builder(activity)
                .setTitle(R.string.update_nudge_title)
                .setMessage(R.string.update_nudge_text)
                .setPositiveButton(R.string.update_nudge_check, (dialog, which) ->
                        Updater.checkNow(activity))
                .setNegativeButton(R.string.update_nudge_later, (DialogInterface.OnClickListener) null)
                .show();
    }

    /** Outside the app, and only if he already lets the app post notifications. */
    public static void notifyIfDue(Context ctx) {
        if (!due(ctx)) {
            return;
        }
        new Prefs(ctx).setUpdateReminderShownAt(System.currentTimeMillis());
        Notifications.post(ctx, NOTIFICATION_ID, Notifications.CHANNEL_REMINDERS,
                ctx.getString(R.string.update_nudge_title),
                ctx.getString(R.string.update_nudge_text));
    }
}
