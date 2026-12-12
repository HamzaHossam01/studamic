package com.studamic.app.focus;

import android.content.Context;
import android.content.SharedPreferences;

import com.studamic.app.data.Prefs;

import org.json.JSONObject;

import java.time.LocalDate;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

/**
 * Watches which app is on screen and adds up the minutes that count as studying.
 * Time in Studamic itself, or in an app the person marked as allowed, counts.
 * Social apps and games never count, and anything else is left alone.
 *
 * The events come from the accessibility service the app already runs, so this
 * needs no extra permission.
 */
public final class StudyWatch {

    /** Nothing longer than this is credited in one go, so a phone left alone adds nothing. */
    private static final long MAX_GAP_MS = 10 * 60_000L;

    private static final Set<String> SOCIAL_AND_GAMES = new HashSet<>(Arrays.asList(
            "com.instagram.android",
            "com.zhiliaoapp.musically",
            "com.ss.android.ugc.trill",
            "com.facebook.katana",
            "com.facebook.lite",
            "com.facebook.orca",
            "com.snapchat.android",
            "com.twitter.android",
            "com.x.android",
            "com.google.android.youtube",
            "com.google.android.apps.youtube.music",
            "com.netflix.mediaclient",
            "com.spotify.music",
            "com.tencent.ig",
            "com.dts.freefireth",
            "com.dts.freefiremax",
            "com.mojang.minecraftpe",
            "com.roblox.client",
            "com.supercell.clashofclans",
            "com.supercell.brawlstars",
            "com.pubg.imobile",
            "com.activision.callofduty.shooter",
            "com.ea.gp.fifamobile",
            "com.king.candycrushsaga"
    ));

    private static final Set<String> NEUTRAL = new HashSet<>(Arrays.asList(
            "com.android.systemui",
            "com.android.launcher",
            "com.google.android.apps.nexuslauncher",
            "com.sec.android.app.launcher",
            "com.android.settings",
            "com.android.dialer",
            "com.google.android.dialer",
            "com.samsung.android.dialer",
            "com.android.phone",
            "com.android.server.telecom",
            "com.android.incallui",
            "com.android.emergency",
            "com.android.permissioncontroller",
            "com.google.android.permissioncontroller",
            "android"
    ));

    private static String lastPackage = "";
    private static long lastMs = 0L;

    private StudyWatch() {
    }

    /** Called for every foreground change. Credits the time the previous app was on screen. */
    public static synchronized void onForeground(Context ctx, String pkg) {
        if (pkg == null || pkg.isEmpty()) {
            return;
        }
        long now = System.currentTimeMillis();
        if (!lastPackage.isEmpty() && lastMs > 0L && !lastPackage.equals(pkg)) {
            long gap = now - lastMs;
            if (gap > 0L) {
                if (gap > MAX_GAP_MS) {
                    gap = MAX_GAP_MS;
                }
                if (countsAsStudy(ctx, lastPackage)) {
                    credit(ctx, gap);
                }
            }
        }
        lastPackage = pkg;
        lastMs = now;
    }

    /** The person left the phone or the screen went off: credit what was earned so far. */
    public static synchronized void pause(Context ctx) {
        if (!lastPackage.isEmpty() && lastMs > 0L) {
            long gap = System.currentTimeMillis() - lastMs;
            if (gap > 0L && gap <= MAX_GAP_MS && countsAsStudy(ctx, lastPackage)) {
                credit(ctx, gap);
            }
        }
        lastMs = System.currentTimeMillis();
    }

    public static boolean countsAsStudy(Context ctx, String pkg) {
        if (pkg == null || pkg.isEmpty()) {
            return false;
        }
        if (pkg.equals(ctx.getPackageName())) {
            return true;
        }
        if (SOCIAL_AND_GAMES.contains(pkg) || NEUTRAL.contains(pkg)) {
            return false;
        }
        return new Prefs(ctx).allowedPackages().contains(pkg);
    }

    /** True when what is on screen right now counts as studying. */
    public static boolean studyingNow(Context ctx) {
        return countsAsStudy(ctx, lastPackage);
    }

    public static String currentPackage() {
        return lastPackage;
    }

    public static int todayMinutes(Context ctx) {
        return minutesOn(ctx, LocalDate.now());
    }

    public static int minutesOn(Context ctx, LocalDate day) {
        try {
            JSONObject map = new JSONObject(map(ctx));
            return map.optInt(day.toString(), 0);
        } catch (Exception e) {
            return 0;
        }
    }

    private static void credit(Context ctx, long ms) {
        int minutes = (int) (ms / 60_000L);
        int carry = (int) (ms % 60_000L);
        if (minutes <= 0 && carry <= 0) {
            return;
        }
        SharedPreferences sp = ctx.getApplicationContext()
                .getSharedPreferences("app", Context.MODE_PRIVATE);
        JSONObject map;
        try {
            map = new JSONObject(sp.getString("study_minutes", "{}"));
        } catch (Exception e) {
            map = new JSONObject();
        }
        String key = LocalDate.now().toString();
        // keep the leftover seconds of this gap so short visits still add up
        int leftover = sp.getInt("study_leftover", 0) + carry;
        int extra = leftover / 60_000;
        leftover = leftover % 60_000;
        int total = map.optInt(key, 0) + minutes + extra;
        try {
            map.put(key, total);
        } catch (Exception ignored) {
            return;
        }
        sp.edit().putString("study_minutes", map.toString())
                .putInt("study_leftover", leftover)
                .apply();
    }

    private static String map(Context ctx) {
        return ctx.getApplicationContext().getSharedPreferences("app", Context.MODE_PRIVATE)
                .getString("study_minutes", "{}");
    }

    /** Called once a minute so time in one app still adds up without a switch. */
    public static synchronized void tick(Context ctx) {
        if (lastPackage.isEmpty() || lastMs <= 0L) {
            return;
        }
        long now = System.currentTimeMillis();
        long gap = now - lastMs;
        if (gap <= 0L) {
            return;
        }
        if (gap > MAX_GAP_MS) {
            gap = MAX_GAP_MS;
        }
        if (countsAsStudy(ctx, lastPackage)) {
            credit(ctx, gap);
        }
        lastMs = now;
    }
}
