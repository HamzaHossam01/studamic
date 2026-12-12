package com.studamic.app.ui;

import android.content.Context;

import com.studamic.app.R;
import com.studamic.app.util.Badges;

/** The small hour marks a subject earns, as text: "10h · 50h". */
public final class BadgeMarks {

    private BadgeMarks() {
    }

    /** The badges that belong to the app as a whole, not one subject. */
    public static String global(Context ctx, int cleanSessions, boolean fullPlanWeek) {
        StringBuilder out = new StringBuilder();
        if (cleanSessions >= 10) {
            if (out.length() > 0) {
                out.append(" · ");
            }
            out.append(ctx.getString(R.string.badge_clean_ten));
        }
        if (fullPlanWeek) {
            if (out.length() > 0) {
                out.append(" · ");
            }
            out.append(ctx.getString(R.string.badge_full_week));
        }
        return out.toString();
    }

    public static String text(Context ctx, long totalMs) {
        StringBuilder out = new StringBuilder();
        for (Integer tier : Badges.earned(totalMs)) {
            if (out.length() > 0) {
                out.append(" · ");
            }
            if (tier == 1) {
                out.append(ctx.getString(R.string.badge_10h));
            } else if (tier == 2) {
                out.append(ctx.getString(R.string.badge_50h));
            } else {
                out.append(ctx.getString(R.string.badge_100h));
            }
        }
        return out.toString();
    }
}
