package com.studamic.app.util;

import android.content.Context;

import com.studamic.app.R;
import com.studamic.app.data.Db;
import com.studamic.app.data.Prefs;
import com.studamic.app.ui.Fmt;

import java.time.LocalDate;
import java.time.ZoneId;

/** The daily hour goal: progress for the home bar and the one notification per day. */
public final class Goals {

    private Goals() {
    }

    public static long goalMs(Context ctx) {
        return new Prefs(ctx).goalHours() * 3600_000L;
    }

    public static long todayMs(Context ctx) {
        ZoneId zone = ZoneId.systemDefault();
        LocalDate today = LocalDate.now(zone);
        long from = today.atStartOfDay(zone).toInstant().toEpochMilli();
        long to = today.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli();
        return Db.get(ctx).totalBetween(from, to);
    }

    /** 0..1, for the progress bar on the home screen. */
    public static float progress(Context ctx) {
        long goal = goalMs(ctx);
        if (goal <= 0L) {
            return 0f;
        }
        return Math.min(1f, todayMs(ctx) / (float) goal);
    }

    public static boolean reached(Context ctx) {
        long goal = goalMs(ctx);
        return goal > 0L && todayMs(ctx) >= goal;
    }

    /** Called after a session is stored; notifies once per day when the goal is met. */
    public static void afterSession(Context ctx) {
        Prefs prefs = new Prefs(ctx);
        String day = LocalDate.now().toString();
        if (day.equals(prefs.goalNotifiedDay())) {
            return;
        }
        if (!reached(ctx)) {
            return;
        }
        prefs.setGoalNotifiedDay(day);
        Notifications.ensureChannels(ctx);
        Notifications.post(ctx, Notifications.ID_GOAL, Notifications.CHANNEL_GOAL,
                ctx.getString(R.string.notif_goal_title),
                ctx.getString(R.string.notif_goal_text, Fmt.duration(todayMs(ctx))));
    }
}
