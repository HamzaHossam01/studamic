package com.studamic.app.util;

import java.util.ArrayList;
import java.util.List;

/** The small marks a subject can earn: 10, 50 and 100 hours in it. */
public final class Badges {

    public static final long TEN_HOURS = 10L * 3_600_000L;
    public static final long FIFTY_HOURS = 50L * 3_600_000L;
    public static final long HUNDRED_HOURS = 100L * 3_600_000L;

    private Badges() {
    }

    /** 0 = none yet, 1 = ten hours, 2 = fifty, 3 = a hundred. */
    public static int hoursTier(long totalMs) {
        if (totalMs >= HUNDRED_HOURS) {
            return 3;
        }
        if (totalMs >= FIFTY_HOURS) {
            return 2;
        }
        if (totalMs >= TEN_HOURS) {
            return 1;
        }
        return 0;
    }

    public static List<Integer> earned(long totalMs) {
        List<Integer> out = new ArrayList<>();
        int tier = hoursTier(totalMs);
        for (int i = 1; i <= tier; i++) {
            out.add(i);
        }
        return out;
    }
}
