package com.studamic.app.cloud;

import android.content.Context;

import com.google.android.gms.tasks.Task;
import com.google.android.gms.tasks.TaskCompletionSource;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.QuerySnapshot;
import com.google.firebase.firestore.SetOptions;
import com.studamic.app.data.Prefs;

import java.util.HashMap;
import java.util.Map;

/**
 * Invitations by username. Sending one changes nothing: the person joins only when they
 * accept it themselves, and the app never adds anyone to a group on its own.
 */
public final class Invites {

    private Invites() {
    }

    private static com.google.firebase.firestore.CollectionReference invites() {
        return Cloud.db().collection("invites");
    }

    /**
     * Sends an invitation. Fails with «no-user» when no account holds the name, «self» for the
     * sender's own name, «already-member» when they are in the group, and «already-invited»
     * when an unanswered invitation is already waiting for them.
     */
    public static Task<Void> send(Context ctx, final String groupId, final String groupName,
                                  String toName) {
        final TaskCompletionSource<Void> out = new TaskCompletionSource<>();
        final String me = Cloud.uid();
        final String name = Names.normalize(toName);
        if (me.isEmpty()) {
            out.setException(new IllegalStateException("signed-out"));
            return out.getTask();
        }
        if (!Names.valid(name)) {
            out.setException(new IllegalStateException("invalid"));
            return out.getTask();
        }
        final Prefs prefs = new Prefs(ctx);
        final String myName = prefs.profileName();
        Names.uidFor(name).addOnFailureListener(out::setException).addOnSuccessListener(toUid -> {
            if (toUid == null || toUid.isEmpty()) {
                out.setException(new IllegalStateException("no-user"));
                return;
            }
            if (toUid.equals(me)) {
                out.setException(new IllegalStateException("self"));
                return;
            }
            // Someone who switched invitations off is told apart from a full group or a lost
            // connection, so the sender hears the real reason instead of a generic failure.
            Cloud.db().collection("invitePrefs").document(toUid).get()
                    .addOnCompleteListener(pref -> {
                        if (pref.isSuccessful() && pref.getResult() != null
                                && Boolean.TRUE.equals(pref.getResult().getBoolean("muted"))) {
                            out.setException(new IllegalStateException("muted"));
                            return;
                        }
                        // A preference that cannot be read is not a reason to refuse the invite.
                        sendToMember(out, groupId, groupName, me, myName, name, toUid);
                    });
        });
        return out.getTask();
    }

    /** The rest of a send, once the person is known and not muted. */
    private static void sendToMember(final TaskCompletionSource<Void> out, final String groupId,
                                     final String groupName, final String me, final String myName,
                                     final String name, final String toUid) {
            DocumentReference member = Cloud.db().collection("groups").document(groupId)
                    .collection("members").document(toUid);
            member.get().addOnFailureListener(out::setException).addOnSuccessListener(found -> {
                if (found.exists()) {
                    out.setException(new IllegalStateException("already-member"));
                    return;
                }
                // One invitation per person per group, at a known address, so a second
                // invitation is a read of that same document instead of a search.
                final DocumentReference invite = invites().document(groupId + "_" + toUid);
                invite.get().addOnFailureListener(out::setException).addOnSuccessListener(waiting -> {
                    if (waiting.exists() && "pending".equals(waiting.getString("status"))) {
                        out.setException(new IllegalStateException("already-invited"));
                        return;
                    }
                    Map<String, Object> row = new HashMap<>();
                    row.put("groupId", groupId);
                    row.put("groupName", groupName == null ? "" : groupName);
                    row.put("fromUid", me);
                    row.put("fromName", myName == null ? "" : myName);
                    row.put("toUid", toUid);
                    row.put("toUsername", name);
                    row.put("status", "pending");
                    row.put("createdAt", System.currentTimeMillis());
                    invite.set(row)
                            .addOnSuccessListener(x -> out.setResult(null))
                            .addOnFailureListener(out::setException);
                });
            });
    }

    /** Invitations waiting for this account. Read by the groups screen. */
    public static Task<QuerySnapshot> waiting() {
        return invites().whereEqualTo("toUid", Cloud.uid())
                .whereEqualTo("status", "pending").get();
    }

    /** Every invitation this account sent, newest first, whatever its answer. */
    public static Task<QuerySnapshot> sent() {
        return invites().whereEqualTo("fromUid", Cloud.uid()).get();
    }

    /** Every invitation this account received, newest first, whatever its answer. */
    public static Task<QuerySnapshot> received() {
        return invites().whereEqualTo("toUid", Cloud.uid()).get();
    }

    /**
     * Accepting is what makes someone a member: the row is written here, not when it is sent.
     * The writes run one after another and every one is checked, so a refusal stops the chain
     * instead of leaving the group's count out of step with its members. The marker written into
     * his own record first is what makes a retry safe: when an earlier attempt may already have
     * moved the count, the retry does not move it a second time.
     */
    public static Task<Void> accept(Context ctx, final DocumentSnapshot invite) {
        final TaskCompletionSource<Void> out = new TaskCompletionSource<>();
        final String me = Cloud.uid();
        final String gid = invite.getString("groupId");
        if (me.isEmpty() || gid == null || gid.isEmpty()) {
            fail(out, "gone");
            return out.getTask();
        }
        final Prefs prefs = new Prefs(ctx);
        final DocumentReference group = Cloud.db().collection("groups").document(gid);
        final DocumentReference mine = group.collection("members").document(me);
        final DocumentReference user = Cloud.db().collection("users").document(me);
        final DocumentReference inviteRef = invite.getReference();

        // His own record is read before it is touched: the marker an earlier attempt left there
        // decides whether the group's count has already been moved for him.
        user.get().addOnFailureListener(e -> fail(out, reason(e)))
                .addOnSuccessListener(record -> {
                    final boolean countedBefore = record != null && record.exists()
                            && gid.equals(record.getString("joining"));
                    group.get().addOnFailureListener(e -> fail(out, reason(e)))
                            .addOnSuccessListener(doc -> {
                                if (doc == null || !doc.exists()) {
                                    fail(out, "gone");
                                    return;
                                }
                                final int max = doc.contains("maxMembers")
                                        ? ((Number) doc.get("maxMembers")).intValue() : 20;
                                final long count = doc.contains("memberCount")
                                        ? ((Number) doc.get("memberCount")).longValue() : 0L;
                                mine.get().addOnFailureListener(e -> fail(out, reason(e)))
                                        .addOnSuccessListener(already -> {
                                            final boolean member = already != null && already.exists();
                                            if (!member && count >= max) {
                                                fail(out, "full");
                                                return;
                                            }
                                            java.util.List<Step> steps = new java.util.ArrayList<>();
                                            if (!member) {
                                                steps.add(() -> {
                                                    Map<String, Object> mark = new HashMap<>();
                                                    mark.put("joining", gid);
                                                    mark.put("updatedAt", System.currentTimeMillis());
                                                    return user.set(mark, SetOptions.merge());
                                                });
                                                if (!countedBefore) {
                                                    steps.add(() -> group.update("memberCount",
                                                            FieldValue.increment(1)));
                                                }
                                                steps.add(() -> mine.set(memberRow(prefs)));
                                            }
                                            steps.add(() -> inviteRef.update("status", "accepted",
                                                    "answeredAt", System.currentTimeMillis()));
                                            steps.add(() -> {
                                                Map<String, Object> home = new HashMap<>();
                                                home.put("groupId", gid);
                                                home.put("updatedAt", System.currentTimeMillis());
                                                home.put("joining", FieldValue.delete());
                                                return user.set(home, SetOptions.merge());
                                            });
                                            chain(out, steps, 0, () -> {
                                                prefs.setCloudGroup(gid);
                                                out.setResult(null);
                                            });
                                        });
                            });
                });
        return out.getTask();
    }

    /** One write in the accept chain: built only once the write before it has landed. */
    private interface Step {
        Task<Void> run();
    }

    private static void chain(final TaskCompletionSource<Void> out,
                              final java.util.List<Step> steps, final int at, final Runnable done) {
        if (at >= steps.size()) {
            done.run();
            return;
        }
        Task<Void> step;
        try {
            step = steps.get(at).run();
        } catch (RuntimeException e) {
            fail(out, reason(e));
            return;
        }
        step.addOnFailureListener(e -> fail(out, reason(e)))
                .addOnSuccessListener(x -> chain(out, steps, at + 1, done));
    }

    /** What a member's row carries: the fields the server checks, then the ones it shows. */
    private static Map<String, Object> memberRow(Prefs prefs) {
        Map<String, Object> member = new HashMap<>();
        member.put("name", prefs.profileName() == null ? "" : prefs.profileName());
        String email = Cloud.email();
        if (!email.isEmpty()) {
            member.put("email", email);
        }
        member.put("monthMinutes", 0L);
        member.put("studying", false);
        member.put("frame", prefs.frameId());
        member.put("showFrame", prefs.showFrame());
        member.put("updatedAt", System.currentTimeMillis());
        return member;
    }

    private static void fail(TaskCompletionSource<Void> out, String why) {
        out.setException(new IllegalStateException(why));
    }

    /**
     * The real reason a write was refused, in words the screens can act on. A refusal by the
     * server is not the same as no connection, and saying the wrong one sends him chasing the
     * wrong problem.
     */
    public static String reason(Throwable error) {
        if (error instanceof com.google.firebase.firestore.FirebaseFirestoreException) {
            com.google.firebase.firestore.FirebaseFirestoreException failure =
                    (com.google.firebase.firestore.FirebaseFirestoreException) error;
            switch (failure.getCode()) {
                case PERMISSION_DENIED:
                    return "refused";
                case UNAVAILABLE:
                case DEADLINE_EXCEEDED:
                    return "offline";
                case UNAUTHENTICATED:
                    return "signed-out";
                case NOT_FOUND:
                    return "gone";
                default:
                    break;
            }
        }
        if (!Cloud.signedIn()) {
            return "signed-out";
        }
        return "failed";
    }

    /** Saying no changes nothing except the invitation's own state. */
    public static Task<Void> decline(DocumentSnapshot invite) {
        return invite.getReference().update("status", "declined",
                "answeredAt", System.currentTimeMillis());
    }
}
