package com.studamic.app.dnd;

import android.app.NotificationManager;
import android.content.Context;

import com.studamic.app.data.Prefs;

/** Turns Do Not Disturb on for a focus session and puts back whatever was there before. */
public final class DndController {

    private DndController() {
    }

    public static boolean hasAccess(Context c) {
        NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
        return nm != null && nm.isNotificationPolicyAccessGranted();
    }

    public static void enableForSession(Context c) {
        Prefs prefs = new Prefs(c);
        if (!prefs.dndDuringSession() || !hasAccess(c)) {
            return;
        }
        NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm == null) {
            return;
        }
        try {
            if (prefs.dndPreviousFilter() < 0) {
                prefs.setDndPreviousFilter(nm.getCurrentInterruptionFilter());
            }
            nm.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_PRIORITY);
        } catch (Exception ignored) {
            // permission revoked between the check and the call
        }
    }

    public static void restore(Context c) {
        Prefs prefs = new Prefs(c);
        int previous = prefs.dndPreviousFilter();
        if (previous < 0) {
            return;
        }
        NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm != null) {
            try {
                nm.setInterruptionFilter(previous);
            } catch (Exception ignored) {
                // nothing we can do; the user keeps control of DND
            }
        }
        prefs.setDndPreviousFilter(-1);
    }
}
