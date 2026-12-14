package com.studamic.app.util;

import com.studamic.app.R;

/**
 * The lifetime ladder: one badge for every step of total study time since the first session,
 * all subjects together. The names, icons and steps are five entries here and nothing else, so
 * changing any of them is a data change.
 */
public final class Ladder {

    /** Hours needed for each step, smallest first. */
    public static final long[] HOURS = {500L, 1000L, 2000L, 4000L, 10000L};

    private static final int[] NAMES = {
            R.string.ladder_1, R.string.ladder_2, R.string.ladder_3,
            R.string.ladder_4, R.string.ladder_5
    };

    private Ladder() {
    }

    /** How many steps this lifetime total has reached. */
    public static int reached(long lifetimeMs) {
        int count = 0;
        for (long hours : HOURS) {
            if (lifetimeMs >= hours * 3_600_000L) {
                count++;
            }
        }
        return count;
    }

    public static int nameRes(int step) {
        return NAMES[Math.max(0, Math.min(NAMES.length - 1, step))];
    }

    public static int count() {
        return HOURS.length;
    }

    /** Hours needed for the next step, or the last step when the ladder is finished. */
    public static long nextHours(long lifetimeMs) {
        for (long hours : HOURS) {
            if (lifetimeMs < hours * 3_600_000L) {
                return hours;
            }
        }
        return HOURS[HOURS.length - 1];
    }
}
