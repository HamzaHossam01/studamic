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
import com.google.android.gms.tasks.TaskCompletionSource;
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

    /**
     * True when an address belongs to the developer account. The build carries only the hash of
     * that address, so the APK itself names nobody.
     */
    public static boolean isDeveloperEmail(String email) {
        if (email == null || email.trim().isEmpty()
                || com.studamic.app.BuildConfig.DEV_EMAIL_SHA256 == null
                || com.studamic.app.BuildConfig.DEV_EMAIL_SHA256.isEmpty()) {
            return false;
        }
        try {
            java.security.MessageDigest md = java.security.MessageDigest.getInstance("SHA-256");
            byte[] hash = md.digest(email.trim().toLowerCase(java.util.Locale.ROOT)
                    .getBytes("UTF-8"));
            StringBuilder hex = new StringBuilder();
            for (byte b : hash) {
                hex.append(String.format("%02x", b));
            }
            return hex.toString().equals(com.studamic.app.BuildConfig.DEV_EMAIL_SHA256);
        } catch (Exception e) {
            return false;
        }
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
        String myHandle = Names.myHandle(ctx);
        Map<String, Object> doc = new HashMap<>();
        doc.put("name", Names.shown(name, myHandle, uid()));
        doc.put("handle", myHandle);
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
        Prefs local = new Prefs(ctx);
        doc.put("studentType", local.studentType());
        // Read by anyone who wants to invite him, and by the server rule that refuses the
        // invitation, so muting holds even for a sender on an older version of the app.
        // The one flag other people may read, kept out of the profile so nothing else leaks
        // with it: it decides whether an invitation may be sent at all.
        db().collection("invitePrefs").document(uid())
                .set(java.util.Collections.singletonMap("muted", local.muteInvites()));
        // Lifetime hours since the first session, so reinstalling does not reset the ladder,
        // and how many invitations this account answered, which is what the title counts.
        long lifetime = Math.max(com.studamic.app.data.Db.get(ctx).totalStudyMs(),
                local.lifetimeFloorMs());
        doc.put("lifetimeMs", lifetime);
        doc.put("callsAnswered", com.studamic.app.data.Db.get(ctx).answeredInvites());
        doc.put("frame", local.frameId());
        doc.put("showFrame", local.showFrame());
        doc.put("updatedAt", System.currentTimeMillis());
        userDoc().set(doc);
        // Every group he is in gets his numbers, so each group's ranking is real even when
        // he has not opened that group for a while.
        java.util.List<String[]> mine = new Prefs(ctx).groups();
        if (groupId != null && !groupId.isEmpty() && !containsGroup(mine, groupId)) {
            mine.add(new String[]{groupId, ""});
        }
        for (String[] group : mine) {
            if (group == null || group[0] == null || group[0].isEmpty()) {
                continue;
            }
            db().collection("groups").document(group[0]).collection("members").document(uid())
                    .set(memberMap(ctx, name, photoBase64, monthMinutes, studying,
                            local.frameId(), local.showFrame()));
            refreshBoard(group[0]);
        }
    }

    private static boolean containsGroup(java.util.List<String[]> groups, String id) {
        for (String[] group : groups) {
            if (group != null && group.length > 0 && id.equals(group[0])) {
                return true;
            }
        }
        return false;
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
            long dayFrom = today.atStartOfDay(zone).toInstant().toEpochMilli();
            long dayMinutes = db.totalBetween(dayFrom, to) / 60_000L;
            prefs.setLastDayMinutes(dayMinutes);
            pushPeopleBoard(ctx, prefs.profileName(), dayMinutes, today.toString());
            prefs.setLastProfilePush(System.currentTimeMillis());
            pullLifetime(ctx, prefs);
        } catch (Throwable ignored) {
            // offline or not signed in: the next attempt will carry the same numbers
        }
    }

    /**
     * Reads the lifetime hours the account carries. A fresh install starts with an empty
     * database, so the account's number is what keeps the ladder where it was.
     */
    public static void pullLifetime(Context ctx, Prefs prefs) {
        if (!signedIn()) {
            return;
        }
        userDoc().get().addOnSuccessListener(doc -> {
            Long remote = doc.getLong("lifetimeMs");
            if (remote != null && remote > prefs.lifetimeFloorMs()) {
                prefs.setLifetimeFloorMs(remote);
            }
        });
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

    private static Map<String, Object> memberMap(Context ctx, String name, String photoBase64,
                                                 long monthMinutes, boolean studying,
                                                 String frame, boolean showFrame) {
        // A member without a chosen name shows the account handle, so the group never sees a blank
        // row and never the group's own name.
        String handle = Names.myHandle(ctx);
        String shown = Names.shown(name, handle, uid());
        Map<String, Object> m = new HashMap<>();
        m.put("name", shown);
        m.put("handle", handle);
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
        // What a member's profile shows about this person: their lifetime hours, how many
        // invitations they answered, their points, and how many days reached each daily step.
        // Published here because this document is the one other members may read.
        m.put("ach", achievementSummary(ctx));
        m.put("studentType", new com.studamic.app.data.Prefs(ctx).studentType());
        m.put("dayMinutes", new com.studamic.app.data.Prefs(ctx).lastDayMinutes());
        m.put("updatedAt", System.currentTimeMillis());
        return m;
    }

    /** The small achievement summary other members are allowed to see. */
    private static Map<String, Object> achievementSummary(Context ctx) {
        com.studamic.app.data.Db db = com.studamic.app.data.Db.get(ctx);
        com.studamic.app.data.Prefs prefs = new com.studamic.app.data.Prefs(ctx);
        java.util.Map<java.time.LocalDate, Long> days = db.dailyTotals();
        Map<String, Object> out = new HashMap<>();
        out.put("life", Math.max(db.totalStudyMs(), prefs.lifetimeFloorMs()));
        out.put("ans", db.answeredInvites());
        out.put("pts", db.pointsTotal());
        for (int i = 0; i < com.studamic.app.util.DailyBadges.count(); i++) {
            out.put("d" + com.studamic.app.util.DailyBadges.HOURS[i],
                    com.studamic.app.util.DailyBadges.times(days, i));
        }
        return out;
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
        // The member row carries the person's own name, never the group's name.
        final String mine = ownerName == null ? "" : ownerName;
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
                    .set(memberMap(ctx, mine, null, 0L, false, new Prefs(ctx).frameId(),
                            new Prefs(ctx).showFrame()))
                    .continueWith(x -> {
                        refreshBoard(ref.getId());
                        return ref;
                    });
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



    /**
     * This person's row on the daily board. The day it belongs to is written with it, so a row
     * from another day is never counted as today's.
     */
    public static void pushPeopleBoard(Context ctx, String name, long dayMinutes, String dayKey) {
        if (!signedIn()) {
            return;
        }
        String handle = Names.myHandle(ctx);
        Map<String, Object> row = new HashMap<>();
        row.put("name", Names.shown(name, handle, uid()));
        row.put("handle", handle);
        row.put("dayMinutes", Math.max(0L, dayMinutes));
        row.put("dayKey", dayKey == null ? "" : dayKey);
        row.put("updatedAt", FieldValue.serverTimestamp());
        db().collection("peopleBoard").document(uid()).set(row);
    }

    /**
     * The server's own clock, so the period a board shows is never taken from the phone. Writing a
     * server timestamp and reading it back is the only clock the app trusts for this.
     */
    public static Task<Long> serverNow() {
        final TaskCompletionSource<Long> out = new TaskCompletionSource<>();
        Map<String, Object> beat = new HashMap<>();
        beat.put("at", FieldValue.serverTimestamp());
        db().collection("meta").document("time").set(beat)
                .addOnFailureListener(out::setException)
                .addOnSuccessListener(x -> db().collection("meta").document("time").get()
                        .addOnFailureListener(out::setException)
                        .addOnSuccessListener(doc -> {
                            com.google.firebase.Timestamp at = doc.getTimestamp("at");
                            if (at == null) {
                                out.setException(new IllegalStateException("no-server-time"));
                                return;
                            }
                            out.setResult(at.toDate().getTime());
                        }));
        return out.getTask();
    }

    /**
     * The exact shape of one board read: filter on the period, order by the score on the server,
     * and take only the top rows. The ordering is the server's job so the ranking is truly
     * app-wide, and it is backed by a composite index on (period, score).
     */
    public static final class BoardQuery {
        public final String collection;
        public final String periodField;
        public final String scoreField;
        public final int limit;

        BoardQuery(String collection, String periodField, String scoreField, int limit) {
            this.collection = collection;
            this.periodField = periodField;
            this.scoreField = scoreField;
            this.limit = limit;
        }

        public Query build(String periodKey) {
            return db().collection(collection).whereEqualTo(periodField, periodKey)
                    .orderBy(scoreField, Query.Direction.DESCENDING)
                    .limit(limit);
        }
    }

    /** The app-wide group ranking for one month, best first. */
    public static final BoardQuery GROUPS_BOARD =
            new BoardQuery("groupBoard", "monthKey", "monthMinutes", 10);

    /** The app-wide people ranking for one day, best first. */
    public static final BoardQuery PEOPLE_BOARD =
            new BoardQuery("peopleBoard", "dayKey", "dayMinutes", 10);

    /** Groups on the app for one month, biggest total first, straight from the server. */
    public static Task<QuerySnapshot> topGroups(String monthKey, int limit) {
        return GROUPS_BOARD.build(monthKey).get();
    }

    /** People on the app for one day, biggest total first, straight from the server. */
    public static Task<QuerySnapshot> topPeople(String dayKey, int limit) {
        return PEOPLE_BOARD.build(dayKey).get();
    }

    /** One person's own row on the daily board. */
    public static Task<DocumentSnapshot> peopleRow(String uid) {
        return db().collection("peopleBoard").document(uid).get();
    }

    /** How many people are above this many minutes today, for a place outside the top. */
    public static Task<QuerySnapshot> peopleAbove(String dayKey, long minutes) {
        return db().collection("peopleBoard").whereEqualTo("dayKey", dayKey)
                .whereGreaterThan("dayMinutes", minutes).get();
    }

    // ------------------------------------------------------------ the app-wide board

    /**
     * Rebuilds one group's row on the app-wide board from its members' hours this month. The row
     * is a plain total on the server, so the ranking shows real groups rather than anything the
     * phone made up, and it is rebuilt whenever a member's hours change.
     */
    public static void refreshBoard(final String groupId) {
        if (!signedIn() || groupId == null || groupId.isEmpty()) {
            return;
        }
        db().collection("groups").document(groupId).collection("members").get()
                .addOnSuccessListener(members -> {
                    long total = 0;
                    for (DocumentSnapshot member : members.getDocuments()) {
                        Object value = member.get("monthMinutes");
                        if (value instanceof Number) {
                            total += ((Number) value).longValue();
                        }
                    }
                    final long sum = total;
                    final int count = members.size();
                    db().collection("groups").document(groupId).get()
                            .addOnSuccessListener(group -> {
                                if (!group.exists()) {
                                    return;
                                }
                                String name = group.getString("name");
                                Map<String, Object> row = new HashMap<>();
                                row.put("name", name == null ? "" : name);
                                row.put("memberCount", count);
                                row.put("monthMinutes", sum);
                                row.put("monthKey",
                                        java.time.LocalDate.now().toString().substring(0, 7));
                                row.put("updatedAt", FieldValue.serverTimestamp());
                                db().collection("groupBoard").document(groupId).set(row);
                            });
                });
    }

    /** The best groups on the app this month, biggest total first. */
    public static Task<QuerySnapshot> topGroups(int limit) {
        return db().collection("groupBoard").orderBy("monthMinutes", Query.Direction.DESCENDING)
                .limit(Math.max(1, limit)).get();
    }

    /** One group's own row on the board, for the case where it is not among the top ones. */
    public static Task<DocumentSnapshot> boardRow(String groupId) {
        return db().collection("groupBoard").document(groupId).get();
    }

    /** How many groups sit above this many hours, so a group outside the top still sees its place. */
    public static Task<QuerySnapshot> groupsAbove(String monthKey, long minutes) {
        return db().collection("groupBoard").whereEqualTo("monthKey", monthKey)
                .whereGreaterThan("monthMinutes", minutes).get();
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

    /**
     * The public index as it is published: a group its owner marked public has a row in
     * publicGroups, and that is the collection read here. The groups collection itself is not
     * listable by rule, on purpose: a list there would hand out private groups too.
     */
    public static Task<QuerySnapshot> publicGroups() {
        return db().collection("publicGroups").limit(30).get();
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
                        .set(memberMap(ctx, name, null, monthMinutes, false,
                                new Prefs(ctx).frameId(), new Prefs(ctx).showFrame())))
                .continueWithTask(task -> {
                    Map<String, Object> mine = new HashMap<>();
                    mine.put("groupId", gid);
                    mine.put("updatedAt", System.currentTimeMillis());
                    return userDoc().set(mine, SetOptions.merge());
                })
                .continueWithTask(task -> {
                    refreshBoard(gid);
                    return task;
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

    // ------------------------------------------------------- the owner's settings

    /**
     * What the owner may change afterwards: the same four answers the create form asks for.
     * The public listing carries the name and follows the group in and out of the list.
     */
    public static Task<Void> updateGroupSettings(String gid, String name, boolean isPublic,
                                                 int maxMembers, int weeklyGoalMinutes) {
        if (gid == null || gid.isEmpty()) {
            return null;
        }
        Map<String, Object> doc = new HashMap<>();
        doc.put("name", name);
        doc.put("isPublic", isPublic);
        doc.put("maxMembers", Math.max(2, Math.min(50, maxMembers)));
        doc.put("weeklyGoalMinutes", Math.max(60, weeklyGoalMinutes));
        doc.put("updatedAt", System.currentTimeMillis());
        DocumentReference ref = db().collection("groups").document(gid);
        return ref.update(doc).continueWithTask(task -> {
            DocumentReference listed = db().collection("publicGroups").document(gid);
            if (isPublic) {
                Map<String, Object> row = new HashMap<>();
                row.put("groupId", gid);
                row.put("name", name);
                return listed.set(row, SetOptions.merge());
            }
            return listed.delete();
        }).continueWithTask(task -> {
            refreshBoard(gid);
            return task;
        });
    }

    /** A new join code, with the old one taken out of the way so it stops working. */
    public static Task<String> regenerateInviteCode(final String gid, final String oldCode) {
        final String code = newInviteCode();
        Map<String, Object> pointer = new HashMap<>();
        pointer.put("groupId", gid);
        return db().collection("groupCodes").document(code).set(pointer)
                .continueWithTask(task -> db().collection("groups").document(gid)
                        .update("inviteCode", code))
                .continueWith(task -> {
                    db().collection("publicGroups").document(gid)
                            .update("inviteCode", code)
                            .addOnFailureListener(e -> { });
                    if (oldCode != null && !oldCode.isEmpty()) {
                        db().collection("groupCodes").document(oldCode).delete()
                                .addOnFailureListener(e -> { });
                    }
                    return code;
                });
    }

    /** Takes one person out of the group and gives their place back. */
    public static Task<Void> removeMember(final String gid, String memberUid) {
        final DocumentReference ref = db().collection("groups").document(gid);
        return ref.collection("members").document(memberUid).delete()
                .continueWithTask(task -> ref.update("memberCount", FieldValue.increment(-1)))
                .continueWithTask(task -> {
                    db().collection("publicGroups").document(gid)
                            .update("memberCount", FieldValue.increment(-1))
                            .addOnFailureListener(e -> { });
                    return task;
                });
    }

    /** Hands the group to another member; the old owner stays a member, with no way back alone. */
    public static Task<Void> transferOwnership(String gid, String newUid, String newName) {
        Map<String, Object> doc = new HashMap<>();
        doc.put("ownerUid", newUid);
        doc.put("ownerName", newName == null ? "" : newName);
        doc.put("updatedAt", System.currentTimeMillis());
        return db().collection("groups").document(gid).update(doc);
    }

    /** Deletes the group itself, its members, its listing, its code and its board row. */
    /** A row that pointed at the group but could not be cleared once the group itself went. */
    public interface DeleteReport {
        void onLeftover(String what, Exception error);
    }

    public static Task<Void> deleteGroup(final String gid, String code) {
        return deleteGroup(gid, code, null);
    }

    /**
     * Ends the group. The rows that point at it are cleared first, while the group is still there:
     * the rules that guard them ask the group who its owner is, and that question needs the group
     * to exist. The group itself goes last, and its result is what the screen reports. A row the
     * rules refuse is logged and reported, never dropped in silence.
     */
    public static Task<Void> deleteGroup(final String gid, String code,
                                         final DeleteReport report) {
        final DocumentReference ref = db().collection("groups").document(gid);
        final String joinCode = code == null ? "" : code;
        java.util.List<Task<Void>> clears = new java.util.ArrayList<>();
        clears.add(dropRow(db().collection("publicGroups").document(gid), "publicGroups", report));
        clears.add(dropRow(db().collection("groupBoard").document(gid), "groupBoard", report));
        if (!joinCode.isEmpty()) {
            clears.add(dropRow(db().collection("groupCodes").document(joinCode), "groupCodes",
                    report));
        }
        return com.google.android.gms.tasks.Tasks.whenAllComplete(clears)
                .continueWithTask(done -> ref.collection("members").get())
                .continueWithTask(members -> {
                    java.util.List<Task<Void>> memberClears = new java.util.ArrayList<>();
                    if (members.isSuccessful() && members.getResult() != null) {
                        for (DocumentSnapshot member : members.getResult().getDocuments()) {
                            memberClears.add(dropRow(
                                    ref.collection("members").document(member.getId()),
                                    "members", report));
                        }
                    } else if (members.getException() != null) {
                        leftover(report, "members", members.getException());
                    }
                    return com.google.android.gms.tasks.Tasks.whenAllComplete(memberClears);
                })
                // The group goes last: whatever happened to the rows above, it is still deleted,
                // and the person is told what is left over.
                .continueWithTask(done -> ref.delete());
    }

    /** Deletes one leftover row, and says so when it is refused. Never fails the chain. */
    private static Task<Void> dropRow(DocumentReference row, final String what,
                                      final DeleteReport report) {
        return row.delete().continueWith(task -> {
            if (!task.isSuccessful()) {
                leftover(report, what, task.getException());
            }
            return null;
        });
    }

    private static void leftover(DeleteReport report, String what, Exception error) {
        android.util.Log.w("Studamic", "could not clear " + what + " after deleting the group",
                error);
        if (report != null) {
            report.onLeftover(what, error);
        }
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
            row.handle = doc.getString("handle");
            row.email = doc.getString("email");
            row.photo = doc.getString("photo");
            row.minutes = doc.contains("monthMinutes")
                    ? ((Number) doc.get("monthMinutes")).longValue() : 0L;
            row.studying = Boolean.TRUE.equals(doc.get("studying"));
            row.dayMinutes = doc.contains("dayMinutes")
                    ? ((Number) doc.get("dayMinutes")).longValue() : 0L;
            row.studentType = doc.contains("studentType")
                    ? ((Number) doc.get("studentType")).intValue() : 0;
            Object ach = doc.get("ach");
            if (ach instanceof java.util.Map) {
                java.util.Map<?, ?> map = (java.util.Map<?, ?>) ach;
                row.lifetimeMs = longOf(map.get("life"));
                row.answered = (int) longOf(map.get("ans"));
                row.points = (int) longOf(map.get("pts"));
                for (String key : new String[]{"d4", "d6", "d8", "d10"}) {
                    row.dayCounts.put(key, longOf(map.get(key)));
                }
            }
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

    private static long longOf(Object value) {
        return value instanceof Number ? ((Number) value).longValue() : 0L;
    }

    /** This account's own row inside one group: his minutes and frame for that group. */
    public static Task<DocumentSnapshot> myMembership(String groupId) {
        return db().collection("groups").document(groupId).collection("members")
                .document(uid()).get();
    }

    public static Query membersQuery(String groupId) {
        return db().collection("groups").document(groupId).collection("members");
    }

    /** Reports how many people are in the group now, every time that changes. */
    public interface CountListener {
        void onCount(int count);
    }

    public static ListenerRegistration watchMemberCount(String groupId, final CountListener listener) {
        return membersQuery(groupId).addSnapshotListener((snapshot, error) -> {
            if (snapshot != null && listener != null) {
                listener.onCount(snapshot.size());
            }
        });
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
        /** The automatic handle this account shows when it has no chosen name. */
        public String handle;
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
        /** What their profile shows: hours today and this month, type and the achievement summary. */
        public long dayMinutes;
        public int studentType;
        public long lifetimeMs;
        public int answered;
        public int points;
        public java.util.Map<String, Long> dayCounts = new HashMap<>();
    }
}
