package com.studamic.app.util;

import com.studamic.app.data.Db;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Map;
import java.util.Set;

/**
 * Streak shields: one earned per seven consecutive days, two held at most,
 * spent automatically to cover a single missed day instead of breaking the streak.
 */
public final class Shields {

    public static final int MAX_HELD = 2;
    private static final String KEY_HELD = "shields_held";
    private static final String KEY_EARNED = "shields_earned";
    private static final String KEY_PAID_STREAK = "shields_paid_streak";
    private static final String KEY_DAY = "shields_day";

    private Shields() {
    }

    public static int held(Db db) {
        return db.meta(KEY_HELD, 0);
    }

    /** Runs at most once a day: covers yesterday if it was missed, then pays out new shields. */
    public static void reconcile(Db db, Map<LocalDate, Long> totals) {
        LocalDate today = LocalDate.now();
        int stamp = today.getYear() * 1000 + today.getDayOfYear();
        if (db.meta(KEY_DAY, 0) == stamp) {
            return;
        }

        Set<String> protectedDays = db.protectedDays();
        int held = db.meta(KEY_HELD, 0);

        LocalDate yesterday = today.minusDays(1);
        boolean yesterdayKept = kept(totals, protectedDays, yesterday);
        boolean dayBeforeKept = kept(totals, protectedDays, yesterday.minusDays(1));
        if (!yesterdayKept && dayBeforeKept && held > 0) {
            db.protectDay(yesterday.toString());
            held--;
            protectedDays = db.protectedDays();
        }

        int streak = Streak.current(db, totals, protectedDays);
        // The streak value shields were last paid out at. A break pulls it down, so the
        // next stretch of seven days can earn a shield again even though the user
        // already reached that milestone once before.
        int paidStreak = db.meta(KEY_PAID_STREAK, -1);
        if (paidStreak < 0) {
            paidStreak = db.meta(KEY_EARNED, 0) * 7;
            db.setMeta(KEY_PAID_STREAK, paidStreak);
        }
        if (streak < paidStreak) {
            paidStreak = streak;
            db.setMeta(KEY_PAID_STREAK, paidStreak);
        }
        int due = streak / 7 - paidStreak / 7;
        if (due > 0) {
            int gained = Math.min(MAX_HELD - held, due);
            if (gained > 0) {
                held += gained;
            }
            db.setMeta(KEY_PAID_STREAK, streak);
            db.setMeta(KEY_EARNED, streak / 7);
        }

        db.setMeta(KEY_HELD, held);
        db.setMeta(KEY_DAY, stamp);
    }

    private static boolean kept(Map<LocalDate, Long> totals, Set<String> protectedDays, LocalDate day) {
        Long total = totals.get(day);
        if (total != null && total > 0L) {
            return true;
        }
        return protectedDays.contains(day.toString());
    }

    /** Sessions are stored with a millisecond timestamp; this is only here for symmetry. */
    static long startOfDay(LocalDate day) {
        return day.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli();
    }
}
