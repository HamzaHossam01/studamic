package com.studamic.app.util;

import java.time.LocalDate;
import java.util.Map;
import java.util.Set;

/** Streak counting that knows about shield-protected days. */
public final class Streak {

    private Streak() {
    }

    /** A day counts once it reaches half the daily goal, so the streak is measured in hours. */
    public static long goalMs(com.studamic.app.data.Db db) {
        int hours = new com.studamic.app.data.Prefs(db.context()).goalHours();
        if (hours <= 0) {
            hours = 3;
        }
        return hours * 3_600_000L / 2L;
    }

    public static int current(com.studamic.app.data.Db db, Map<LocalDate, Long> totals,
                              Set<String> protectedDays) {
        return current(totals, protectedDays, goalMs(db));
    }

    public static int longest(com.studamic.app.data.Db db, Map<LocalDate, Long> totals,
                              Set<String> protectedDays) {
        return longest(totals, protectedDays, goalMs(db));
    }

    /** Consecutive days ending today (or yesterday), counting protected days as kept. */
    public static int current(Map<LocalDate, Long> totals, Set<String> protectedDays) {
        return current(totals, protectedDays, 0L);
    }

    public static int current(Map<LocalDate, Long> totals, Set<String> protectedDays, long minMs) {
        LocalDate day = LocalDate.now();
        if (!kept(totals, protectedDays, day, minMs)) {
            day = day.minusDays(1);
        }
        int count = 0;
        while (kept(totals, protectedDays, day, minMs)) {
            count++;
            day = day.minusDays(1);
        }
        return count;
    }

    public static int longest(Map<LocalDate, Long> totals, Set<String> protectedDays) {
        return longest(totals, protectedDays, 0L);
    }

    public static int longest(Map<LocalDate, Long> totals, Set<String> protectedDays, long minMs) {
        int best = 0;
        int run = 0;
        LocalDate latest = null;
        LocalDate earliest = null;
        for (LocalDate d : totals.keySet()) {
            if (latest == null || d.isAfter(latest)) {
                latest = d;
            }
            if (earliest == null || d.isBefore(earliest)) {
                earliest = d;
            }
        }
        if (latest == null || earliest == null) {
            return 0;
        }
        LocalDate cursor = latest;
        while (!cursor.isBefore(earliest)) {
            if (kept(totals, protectedDays, cursor, minMs)) {
                run++;
                if (run > best) {
                    best = run;
                }
            } else {
                run = 0;
            }
            cursor = cursor.minusDays(1);
        }
        return best;
    }

    static boolean kept(Map<LocalDate, Long> totals, Set<String> protectedDays, LocalDate day,
                        long minMs) {
        Long total = totals.get(day);
        if (total != null && total > 0L && total >= minMs) {
            return true;
        }
        return protectedDays.contains(day.toString());
    }
}
