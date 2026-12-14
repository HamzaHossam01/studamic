package com.studamic.app.cloud;

import android.content.Context;

import com.google.firebase.firestore.DocumentSnapshot;
import com.studamic.app.R;
import com.studamic.app.data.Db;
import com.studamic.app.data.Prefs;
import com.studamic.app.util.Notifications;

/**
 * Carries the invitations between the two people they belong to: posting the notification when
 * one arrives, and paying the bonus when one is answered.
 *
 * The bonus is paid once per pair per day on each side, keyed by the day and the friend, so the
 * same two people cannot keep collecting it by sending more invitations.
 */
public final class NudgeSync {

    /** What each side earns for one answered invitation. */
    public static final int BONUS_POINTS = 20;

    /** The notification id used for an arriving invitation. */
    private static final int ID_CALL = 46;

    private NudgeSync() {
    }

    private static String dayKey() {
        return java.time.LocalDate.now().toString();
    }

    /**
     * Called when a session starts. An invitation that is still inside its half hour is answered
     * here, and both sides are paid. Older ones are left alone: the moment has passed.
     */
    public static void onSessionStart(final Context ctx) {
        if (!Cloud.signedIn()) {
            return;
        }
        Nudges.waiting().addOnSuccessListener(snapshot -> {
            long now = System.currentTimeMillis();
            for (DocumentSnapshot nudge : snapshot.getDocuments()) {
                Long sent = nudge.getLong("createdAt");
                if (sent == null || now - sent > Nudges.ANSWER_WINDOW_MS) {
                    continue;
                }
                String from = nudge.getString("fromUid");
                if (from == null || from.isEmpty()) {
                    continue;
                }
                boolean paid = Db.get(ctx).creditBonus(dayKey() + "|" + from, now, BONUS_POINTS);
                Nudges.answer(nudge, now);
                if (paid) {
                    android.os.Handler main = new android.os.Handler(
                            android.os.Looper.getMainLooper());
                    main.post(() -> android.widget.Toast.makeText(ctx,
                            ctx.getString(R.string.call_answered, BONUS_POINTS),
                            android.widget.Toast.LENGTH_LONG).show());
                }
            }
        });
    }

    /**
     * Called when the app opens: shows a notification for any invitation not shown yet, and pays
     * the sender's side of any invitation that was answered today.
     */
    public static void onAppOpen(final Context ctx) {
        if (!Cloud.signedIn()) {
            return;
        }
        final Prefs prefs = new Prefs(ctx);
        Nudges.waiting().addOnSuccessListener(snapshot -> {
            long now = System.currentTimeMillis();
            for (DocumentSnapshot nudge : snapshot.getDocuments()) {
                Long sent = nudge.getLong("createdAt");
                if (sent == null || now - sent > Nudges.ANSWER_WINDOW_MS) {
                    continue;
                }
                String id = nudge.getId();
                if (prefs.seenNudge(id)) {
                    continue;
                }
                String fromName = nudge.getString("fromName");
                String who = fromName == null || fromName.trim().isEmpty()
                        ? ctx.getString(R.string.groups_untitled) : fromName;
                Notifications.post(ctx, ID_CALL, Notifications.CHANNEL_ALERTS,
                        ctx.getString(R.string.call_received_title, who),
                        ctx.getString(R.string.call_received_body));
                prefs.markNudgeSeen(id);
            }
        });
        Nudges.answeredSent().addOnSuccessListener(snapshot -> {
            long now = System.currentTimeMillis();
            for (DocumentSnapshot nudge : snapshot.getDocuments()) {
                Long answered = nudge.getLong("answeredAt");
                Long sent = nudge.getLong("createdAt");
                if (answered == null || sent == null || answered - sent > Nudges.ANSWER_WINDOW_MS) {
                    continue;
                }
                String to = nudge.getString("toUid");
                if (to == null || to.isEmpty()) {
                    continue;
                }
                String day = java.time.Instant.ofEpochMilli(answered)
                        .atZone(java.time.ZoneId.systemDefault()).toLocalDate().toString();
                Db.get(ctx).creditBonus(day + "|" + to, now, BONUS_POINTS);
            }
        });
    }
}
