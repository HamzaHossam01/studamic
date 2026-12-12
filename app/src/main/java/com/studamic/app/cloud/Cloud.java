package com.studamic.app.cloud;

import android.content.Context;
import android.content.Intent;

import com.google.android.gms.auth.api.signin.GoogleSignIn;
import com.google.android.gms.auth.api.signin.GoogleSignInAccount;
import com.google.android.gms.auth.api.signin.GoogleSignInClient;
import com.google.android.gms.auth.api.signin.GoogleSignInOptions;
import com.google.firebase.auth.AuthCredential;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.auth.GoogleAuthProvider;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;
import com.google.firebase.firestore.Query;
import com.google.firebase.firestore.QuerySnapshot;
import com.google.firebase.firestore.SetOptions;
import com.google.android.gms.tasks.Task;
import com.studamic.app.data.Prefs;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * The only part of the app that talks to the internet: signing in with Google,
 * the shared profile, and study groups. Everything else works offline, and none
 * of this runs until the person signs in on purpose.
 */
public final class Cloud {

    /** The web client from google-services.json, needed for a Firebase id token. */
    public static final String WEB_CLIENT_ID =
            "726707606563-d48l78fqcjsk46omrk9vthe85b8kfvic.apps.googleusercontent.com";

    private Cloud() {
    }

    // ------------------------------------------------------------------ auth

    public static GoogleSignInClient client(Context ctx) {
        GoogleSignInOptions options = new GoogleSignInOptions.Builder(
                GoogleSignInOptions.DEFAULT_SIGN_IN)
                .requestIdToken(WEB_CLIENT_ID)
                .requestEmail()
                .build();
        return GoogleSignIn.getClient(ctx, options);
    }

    public static Intent signInIntent(Context ctx) {
        return client(ctx).getSignInIntent();
    }

    public static FirebaseUser user() {
        try {
            return FirebaseAuth.getInstance().getCurrentUser();
        } catch (Throwable ignored) {
            return null; // Firebase not ready: everything cloud simply stays off
        }
    }

    /** The signed-in account's email, or "" when nobody is signed in. */
    public static String email() {
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        return user == null || user.getEmail() == null ? "" : user.getEmail();
    }

    public static boolean signedIn() {
        return user() != null;
    }

    public static String uid() {
        FirebaseUser u = user();
        return u == null ? "" : u.getUid();
    }

    public static Task<?> signInWithAccount(GoogleSignInAccount account) {
        if (account == null || account.getIdToken() == null) {
            return null;
        }
        AuthCredential credential = GoogleAuthProvider.getCredential(account.getIdToken(), null);
        return FirebaseAuth.getInstance().signInWithCredential(credential);
    }

    public static void signOut(Context ctx) {
        try {
            FirebaseAuth.getInstance().signOut();
        } catch (Throwable ignored) {
            // nothing to sign out of
        }
        client(ctx).signOut();
    }

    public static FirebaseFirestore db() {
        return FirebaseFirestore.getInstance();
    }

    private static boolean ready() {
        try {
            FirebaseFirestore.getInstance();
            return true;
        } catch (Throwable ignored) {
            return false;
        }
    }

    // --------------------------------------------------------------- profile

    private static DocumentReference userDoc() {
        return db().collection("users").document(uid());
    }

    /** Writes the profile the groups screens read: name, photo, points and this month's minutes. */
    public static void syncProfile(Context ctx, String name, String photoBase64,
                                   int points, int level, long monthMinutes,
                                   String monthKey, int seasonHours, String groupId,
                                   boolean studying) {
        if (!signedIn()) {
            return;
        }
        Map<String, Object> doc = new HashMap<>();
        doc.put("name", name == null ? "" : name);
        if (photoBase64 != null) {
            doc.put("photo", photoBase64);
        }
        doc.put("points", points);
        doc.put("level", level);
        doc.put("monthMinutes", monthMinutes);
        doc.put("monthKey", monthKey);
        doc.put("seasonHours", seasonHours);
        doc.put("groupId", groupId == null ? "" : groupId);
        doc.put("studying", studying);
        doc.put("studentType", new Prefs(ctx).studentType());
        Prefs local = new Prefs(ctx);
        doc.put("frame", local.frameId());
        doc.put("showFrame", local.showFrame());
        doc.put("updatedAt", System.currentTimeMillis());
        userDoc().set(doc);
        if (groupId != null && !groupId.isEmpty()) {
            db().collection("groups").document(groupId).collection("members").document(uid())
                    .set(memberMap(name, photoBase64, monthMinutes, studying,
                            local.frameId(), local.showFrame()));
        }
    }

    /** Pushes points, level and this month's minutes so the group ranking shows real numbers. */
    public static void pushProfile(Context ctx) {
        if (!signedIn()) {
            return;
        }
        try {
            Prefs prefs = new Prefs(ctx);
            com.studamic.app.data.Db db = com.studamic.app.data.Db.get(ctx);
            java.time.LocalDate today = java.time.LocalDate.now();
            java.time.ZoneId zone = java.time.ZoneId.systemDefault();
            long from = today.withDayOfMonth(1).atStartOfDay(zone).toInstant().toEpochMilli();
            long to = today.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli();
            long monthMinutes = db.totalBetween(from, to) / 60_000L;
            int points = db.pointsTotal();
            syncProfile(ctx, prefs.profileName(), null, points,
                    com.studamic.app.util.Rewards.level(points), monthMinutes,
                    today.toString().substring(0, 7),
                    (int) com.studamic.app.util.Challenges.seasonHours(ctx),
                    prefs.cloudGroup(), false);
            prefs.setLastProfilePush(System.currentTimeMillis());
        } catch (Throwable ignored) {
            // offline or not signed in: the next attempt will carry the same numbers
        }
    }

    public static void setStudying(String groupId, String name, boolean studying) {
        if (!signedIn()) {
            return;
        }
        userDoc().update("studying", studying, "updatedAt", System.currentTimeMillis());
        if (groupId != null && !groupId.isEmpty()) {
            db().collection("groups").document(groupId).collection("members").document(uid())
                    .update("studying", studying, "updatedAt", System.currentTimeMillis());
        }
    }

    /** Writes the frame choice on its own, so a toggle lands without waiting for a profile sync. */
    public static void setFrame(Context ctx, String groupId, String frameId, boolean showFrame) {
        if (!signedIn()) {
            return;
        }
        String frame = frameId == null ? "" : frameId;
        Map<String, Object> fields = new HashMap<>();
        fields.put("frame", frame);
        fields.put("showFrame", showFrame);
        fields.put("updatedAt", System.currentTimeMillis());
        userDoc().set(fields, SetOptions.merge());
        if (groupId != null && !groupId.isEmpty()) {
            db().collection("groups").document(groupId).collection("members").document(uid())
                    .set(fields, SetOptions.merge());
        }
    }

    private static Map<String, Object> memberMap(String name, String photoBase64,
                                                 long monthMinutes, boolean studying,
                                                 String frame, boolean showFrame) {
        Map<String, Object> m = new HashMap<>();
        m.put("name", name == null ? "" : name);
        String email = email();
        if (!email.isEmpty()) {
            m.put("email", email);
        }
        if (photoBase64 != null) {
            m.put("photo", photoBase64);
        }
        m.put("monthMinutes", monthMinutes);
        m.put("studying", studying);
        m.put("frame", frame == null ? "" : frame);
        m.put("showFrame", showFrame);
        m.put("updatedAt", System.currentTimeMillis());
        return m;
    }

    // ---------------------------------------------------------------- groups

    /** Six letters and digits, easy to read out loud. */
    public static String newInviteCode() {
        String alphabet = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
        StringBuilder out = new StringBuilder();
        java.util.Random random = new java.util.Random();
        for (int i = 0; i < 6; i++) {
            out.append(alphabet.charAt(random.nextInt(alphabet.length())));
        }
        return out.toString();
    }

    public static Task<DocumentReference> createGroup(Context ctx, String name, String ownerName,
                                                      boolean isPublic, int maxMembers,
                                                      int weeklyGoalMinutes) {
        Map<String, Object> doc = new HashMap<>();
        doc.put("name", name);
        doc.put("ownerUid", uid());
        doc.put("ownerName", ownerName == null ? "" : ownerName);
        doc.put("inviteCode", newInviteCode());
        doc.put("isPublic", isPublic);
        doc.put("maxMembers", Math.max(2, Math.min(50, maxMembers)));
        doc.put("weeklyGoalMinutes", Math.max(60, weeklyGoalMinutes));
        doc.put("createdAt", System.currentTimeMillis());
        doc.put("memberCount", 1);
        final String me = uid();
        final String mine = name == null ? "" : name;
        final String code = (String) doc.get("inviteCode");
        return db().collection("groups").add(doc).continueWithTask(task -> {
            DocumentReference ref = task.getResult();
            // The code points at the group, so a code is enough to join without listing anything.
            Map<String, Object> pointer = new HashMap<>();
            pointer.put("groupId", ref.getId());
            db().collection("groupCodes").document(code).set(pointer);
            if (Boolean.TRUE.equals(doc.get("isPublic"))) {
                publicIndex(ref.getId(), (String) doc.get("name"), code, 1L);
            }
            Map<String, Object> mineFields = new HashMap<>();
            mineFields.put("groupId", ref.getId());
            mineFields.put("updatedAt", System.currentTimeMillis());
            userDoc().set(mineFields, SetOptions.merge());
            // The creator is a member of the group they just made, same as anyone who joins.
            return db().collection("groups").document(ref.getId()).collection("members")
                    .document(me)
                    .set(memberMap(mine, null, 0L, false, new Prefs(ctx).frameId(),
                            new Prefs(ctx).showFrame()))
                    .continueWith(x -> ref);
        });
    }

    /** A code is enough: it points at the group, so no group is ever listed to find one. */
    public static Task<DocumentSnapshot> findGroupByCode(String code) {
        final String key = code.trim().toUpperCase(Locale.US);
        return db().collection("groupCodes").document(key).get()
                .continueWithTask(task -> {
                    DocumentSnapshot pointer = task.getResult();
                    String gid = pointer == null || !pointer.exists()
                            ? null : pointer.getString("groupId");
                    if (gid == null || gid.isEmpty()) {
                        com.google.android.gms.tasks.TaskCompletionSource<DocumentSnapshot> none =
                                new com.google.android.gms.tasks.TaskCompletionSource<>();
                        none.setResult(null);
                        return none.getTask();
                    }
                    return db().collection("groups").document(gid).get();
                });
    }

    /** The public index: only a group its owner marked public ever lands here. */
    private static void publicIndex(String gid, String name, String code, long memberCount) {
        Map<String, Object> row = new HashMap<>();
        row.put("groupId", gid);
        row.put("name", name == null ? "" : name);
        row.put("inviteCode", code == null ? "" : code);
        row.put("memberCount", memberCount);
        db().collection("publicGroups").document(gid).set(row, SetOptions.merge());
    }

    public static Task<QuerySnapshot> publicGroups() {
        return db().collection("groups").whereEqualTo("isPublic", true).limit(30).get();
    }

    /** Adds the person to a group when there is still room, using the count on the group. */
    public static Task<Void> joinGroup(Context ctx, DocumentSnapshot group, String name,
                                       long monthMinutes) {
        final String gid = group.getId();
        final int max = group.contains("maxMembers")
                ? ((Number) group.get("maxMembers")).intValue() : 20;
        final long count = group.contains("memberCount")
                ? ((Number) group.get("memberCount")).longValue() : 0L;
        if (count >= max) {
            com.google.android.gms.tasks.TaskCompletionSource<Void> full =
                    new com.google.android.gms.tasks.TaskCompletionSource<>();
            full.setException(new IllegalStateException("full"));
            return full.getTask();
        }
        DocumentReference ref = db().collection("groups").document(gid);
        db().collection("publicGroups").document(gid).update("memberCount", FieldValue.increment(1));
        return ref.update("memberCount", FieldValue.increment(1))
                .continueWithTask(task -> ref.collection("members").document(uid())
                        .set(memberMap(name, null, monthMinutes, false,
                                new Prefs(ctx).frameId(), new Prefs(ctx).showFrame())))
                .continueWithTask(task -> {
                    Map<String, Object> mine = new HashMap<>();
                    mine.put("groupId", gid);
                    mine.put("updatedAt", System.currentTimeMillis());
                    return userDoc().set(mine, SetOptions.merge());
                });
    }

    public static Task<Void> leaveGroup(String groupId) {
        if (groupId == null || groupId.isEmpty()) {
            return null;
        }
        // Give the place back first: the rule lets a member lower the count, and the
        // member row has to still be there for that.
        db().collection("groups").document(groupId).update("memberCount", FieldValue.increment(-1));
        db().collection("publicGroups").document(groupId).update("memberCount", FieldValue.increment(-1));
        db().collection("groups").document(groupId).collection("members").document(uid()).delete();
        Map<String, Object> mine = new HashMap<>();
        mine.put("groupId", "");
        mine.put("updatedAt", System.currentTimeMillis());
        return userDoc().set(mine, SetOptions.merge());
    }

    /** Ranking rows, biggest first, read straight from the group's members. */
    public static List<RankRow> rank(QuerySnapshot snapshot, int weeklyGoalMinutes) {
        List<RankRow> rows = new ArrayList<>();
        if (snapshot == null) {
            return rows;
        }
        for (DocumentSnapshot doc : snapshot.getDocuments()) {
            RankRow row = new RankRow();
            row.uid = doc.getId();
            row.name = doc.getString("name");
            row.email = doc.getString("email");
            row.photo = doc.getString("photo");
            row.minutes = doc.contains("monthMinutes")
                    ? ((Number) doc.get("monthMinutes")).longValue() : 0L;
            row.studying = Boolean.TRUE.equals(doc.get("studying"));
            row.frame = doc.getString("frame");
            row.showFrame = !Boolean.FALSE.equals(doc.get("showFrame"));
            row.goalPercent = weeklyGoalMinutes <= 0 ? 0
                    : (int) Math.min(100, row.minutes * 100 / weeklyGoalMinutes);
            rows.add(row);
        }
        Collections.sort(rows, new Comparator<RankRow>() {
            @Override
            public int compare(RankRow a, RankRow b) {
                return Long.compare(b.minutes, a.minutes);
            }
        });
        return rows;
    }

    public static Query membersQuery(String groupId) {
        return db().collection("groups").document(groupId).collection("members");
    }

    public static ListenerRegistration watchMembers(String groupId, Runnable onChange) {
        return membersQuery(groupId).addSnapshotListener((snapshot, error) -> {
            if (onChange != null) {
                onChange.run();
            }
        });
    }

    public static Task<DocumentSnapshot> group(String groupId) {
        return db().collection("groups").document(groupId).get();
    }

    /** One row in the group ranking. */
    public static class RankRow {
        public String uid;
        public String name;
        public String email;
        public String photo;
        public long minutes;
        public boolean studying;
        public int goalPercent;
        /** The person who made the group. */
        public boolean isOwner;
        /** The frame this member chose, and whether they let the group see it. */
        public String frame;
        public boolean showFrame;
    }
}
