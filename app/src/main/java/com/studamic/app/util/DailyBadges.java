package com.studamic.app.util;

import com.studamic.app.R;

import java.time.LocalDate;
import java.util.Map;

/**
 * The daily badges: four, six, eight and ten hours inside one day. Unlike the lifetime ladder
 * these are earned again every day they are reached, so the page shows how many times each has
 * been earned and whether today has one. Steps and names are four entries here, nothing else.
 */
public final class DailyBadges {

    public static final long[] HOURS = {4L, 6L, 8L, 10L};

    private static final int[] NAMES = {
            R.string.day_badge_1, R.string.day_badge_2,
            R.string.day_badge_3, R.string.day_badge_4
    };

    private DailyBadges() {
    }

    public static int count() {
        return HOURS.length;
    }

    public static int nameRes(int step) {
        return NAMES[Math.max(0, Math.min(NAMES.length - 1, step))];
    }

    /** How many days reached this step. */
    public static int times(Map<LocalDate, Long> days, int step) {
        if (days == null) {
            return 0;
        }
        long need = HOURS[step] * 3_600_000L;
        int times = 0;
        for (Long total : days.values()) {
            if (total != null && total >= need) {
                times++;
            }
        }
        return times;
    }

    /** How many times each step was reached, in step order. */
    public static int[] counts(Map<LocalDate, Long> days) {
        int[] out = new int[count()];
        for (int i = 0; i < out.length; i++) {
            out[i] = times(days, i);
        }
        return out;
    }

    /** Whether today already reached this step. */
    /** Which steps today has reached, in step order. */
    public static boolean[] reachedToday(Map<LocalDate, Long> days) {
        boolean[] out = new boolean[count()];
        for (int i = 0; i < out.length; i++) {
            out[i] = reachedToday(days, i);
        }
        return out;
    }

    public static boolean reachedToday(Map<LocalDate, Long> days, int step) {
        if (days == null) {
            return false;
        }
        Long today = days.get(LocalDate.now());
        return today != null && today >= HOURS[step] * 3_600_000L;
    }
}
