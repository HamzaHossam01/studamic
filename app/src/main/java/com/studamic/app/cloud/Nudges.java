package com.studamic.app.cloud;

import android.content.Context;

import com.google.android.gms.tasks.Task;
import com.google.android.gms.tasks.TaskCompletionSource;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.QuerySnapshot;
import com.studamic.app.data.Prefs;

import java.util.HashMap;
import java.util.Map;

/**
 * «دعوة للاجتهاد»: one member asking another to leave the distractions and study. It is a
 * message, never a command: the person who receives it decides what to do with it.
 *
 * Two rules live here because they are about other people's attention: nobody may send more
 * than {@link #PER_DAY} in a day, and nobody may send one at all to a person who switched
 * invitations off. The daily count is read from the invitations already stored for the account,
 * so clearing the app or reinstalling does not hand out a fresh allowance.
 */
public final class Nudges {

    /** The most one account may send in a day. */
    public static final int PER_DAY = 10;

    /** How long after an invitation a session still counts as answering it. */
    public static final long ANSWER_WINDOW_MS = 30L * 60L * 1000L;

    private Nudges() {
    }

    private static com.google.firebase.firestore.CollectionReference nudges() {
        return Cloud.db().collection("nudges");
    }

    private static long startOfToday() {
        java.util.Calendar c = java.util.Calendar.getInstance();
        c.set(java.util.Calendar.HOUR_OF_DAY, 0);
        c.set(java.util.Calendar.MINUTE, 0);
        c.set(java.util.Calendar.SECOND, 0);
        c.set(java.util.Calendar.MILLISECOND, 0);
        return c.getTimeInMillis();
    }

    /**
     * Sends an invitation. Fails with «muted» when that person switched invitations off,
     * «daily-limit» when today's allowance is used up, and «self» for his own account.
     */
    public static Task<Void> send(Context ctx, final String toUid, final String toName) {
        final TaskCompletionSource<Void> out = new TaskCompletionSource<>();
        final String me = Cloud.uid();
        if (me.isEmpty()) {
            out.setException(new IllegalStateException("signed-out"));
            return out.getTask();
        }
        if (toUid == null || toUid.isEmpty() || toUid.equals(me)) {
            out.setException(new IllegalStateException("self"));
            return out.getTask();
        }
        final Prefs prefs = new Prefs(ctx);
        final String myName = prefs.profileName();
        Cloud.db().collection("invitePrefs").document(toUid).get()
                .addOnFailureListener(out::setException)
                .addOnSuccessListener(target -> {
                    Boolean muted = target.getBoolean("muted");
                    if (muted != null && muted) {
                        out.setException(new IllegalStateException("muted"));
                        return;
                    }
                    sentToday(me).addOnFailureListener(out::setException).addOnSuccessListener(today -> {
                        if (today.size() >= PER_DAY) {
                            out.setException(new IllegalStateException("daily-limit"));
                            return;
                        }
                        long now = System.currentTimeMillis();
                        Map<String, Object> row = new HashMap<>();
                        row.put("fromUid", me);
                        row.put("fromName", myName == null ? "" : myName);
                        row.put("toUid", toUid);
                        row.put("toName", toName == null ? "" : toName);
                        row.put("status", "sent");
                        row.put("createdAt", now);
                        nudges().document(me + "_" + toUid + "_" + now).set(row)
                                .addOnSuccessListener(x -> out.setResult(null))
                                .addOnFailureListener(out::setException);
                    });
                });
        return out.getTask();
    }

    /** The invitations this account sent since midnight. The count is the daily allowance. */
    public static Task<QuerySnapshot> sentToday(String me) {
        return nudges().whereEqualTo("fromUid", me)
                .whereGreaterThanOrEqualTo("createdAt", startOfToday()).get();
    }

    /** Invitations waiting for this account, newest first. */
    public static Task<QuerySnapshot> waiting() {
        return nudges().whereEqualTo("toUid", Cloud.uid())
                .whereEqualTo("status", "sent").get();
    }

    /** The invitations this account sent that were answered, for the achievement. */
    public static Task<QuerySnapshot> answeredSent() {
        return nudges().whereEqualTo("fromUid", Cloud.uid())
                .whereEqualTo("status", "answered").get();
    }

    /**
     * The person who received the invitation says he is on it. Only he may write this, and only
     * once: the invitation becomes «answered» and the time is kept, which is what pays the
     * bonus on both sides.
     */
    public static Task<Void> answer(DocumentSnapshot nudge, long atMs) {
        TaskCompletionSource<Void> out = new TaskCompletionSource<>();
        DocumentReference doc = nudge.getReference();
        Map<String, Object> row = new HashMap<>();
        row.put("status", "answered");
        row.put("answeredAt", atMs);
        doc.update(row).addOnSuccessListener(x -> out.setResult(null))
                .addOnFailureListener(out::setException);
        return out.getTask();
    }
}
