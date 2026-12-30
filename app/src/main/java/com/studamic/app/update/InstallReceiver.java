package com.studamic.app.update;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

import com.studamic.app.MainActivity;
import com.studamic.app.R;
import com.studamic.app.util.Notifications;

/**
 * The app was just replaced by the update it downloaded. The system has already closed it, so this
 * opens the new version instead of leaving the person on the home screen wondering whether the
 * install worked. When the phone refuses to open an app from the background, a notification does
 * the same job with one tap.
 */
public class InstallReceiver extends BroadcastReceiver {

    public static final int ID_UPDATED = 52;

    @Override
    public void onReceive(Context context, Intent intent) {
        if (context == null || intent == null
                || !Intent.ACTION_MY_PACKAGE_REPLACED.equals(intent.getAction())) {
            return;
        }
        // The new copy starts clean: no old skip, no old check time, no stale pending file.
        try {
            com.studamic.app.data.Prefs prefs = new com.studamic.app.data.Prefs(context);
            prefs.setUpdateCheckedAt(0L);
            prefs.setUpdateSkipped("");
            prefs.setPendingInstall("");
        } catch (Throwable ignored) {
            // a preference that would not clear is never worth a crash
        }
        try {
            Intent open = new Intent(context, MainActivity.class);
            open.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
            context.startActivity(open);
            return;
        } catch (Throwable ignored) {
            // Android 10 and later may refuse a screen opened from the background
        }
        try {
            Notifications.ensureChannels(context);
            Notifications.post(context, ID_UPDATED, Notifications.CHANNEL_ALERTS,
                    context.getString(R.string.update_ready_title),
                    context.getString(R.string.update_ready_body));
        } catch (Throwable ignored) {
            // a missing notification is never worth a crash
        }
    }
}
