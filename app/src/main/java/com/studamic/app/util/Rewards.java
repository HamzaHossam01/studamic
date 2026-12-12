package com.studamic.app.util;

import com.studamic.app.R;

/** Points, levels and the tier names. Everything is computed from the user's own sessions. */
public final class Rewards {

    public static final int POINTS_PER_LEVEL = 300;

    private Rewards() {
    }

    /**
     * One point per focused minute. A session with no distractions doubles it,
     * strict mode adds a quarter, and distracted time never counts.
     */
    public static int pointsFor(long focusedMs, int distractions, boolean strict) {
        long minutes = focusedMs / 60_000L;
        if (minutes <= 0L) {
            return 0;
        }
        double points = minutes;
        if (distractions == 0) {
            points *= 2.0;
        }
        if (strict) {
            points *= 1.25;
        }
        return (int) Math.round(points);
    }

    public static int level(int points) {
        return Math.max(1, points / POINTS_PER_LEVEL + 1);
    }

    public static int intoLevel(int points) {
        return Math.max(0, points % POINTS_PER_LEVEL);
    }

    public static int levelProgressPercent(int points) {
        return Math.min(100, intoLevel(points) * 100 / POINTS_PER_LEVEL);
    }

    /** Six tiers, from the first session to legendary. */
    public static int tierNameRes(int points) {
        int level = level(points);
        if (level >= 6) {
            return R.string.tier_legendary;
        }
        switch (level) {
            case 1:
                return R.string.tier_beginner;
            case 2:
                return R.string.tier_learner;
            case 3:
                return R.string.tier_steady;
            case 4:
                return R.string.tier_focused;
            case 5:
                return R.string.tier_master;
            default:
                return R.string.tier_legendary;
        }
    }
}
