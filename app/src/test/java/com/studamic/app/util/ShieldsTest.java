package com.studamic.app.util;

import static org.junit.Assert.assertEquals;

import android.content.Context;

import androidx.test.core.app.ApplicationProvider;

import com.studamic.app.data.Db;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.Map;

@RunWith(RobolectricTestRunner.class)
public class ShieldsTest {

    private Db db;

    @Before
    public void setUp() {
        Context ctx = ApplicationProvider.getApplicationContext();
        db = Db.get(ctx);
        db.setMeta("shields_held", 0);
        db.setMeta("shields_earned", 0);
        db.setMeta("shields_paid_streak", 0);
        db.setMeta("shields_day", 0);
    }

    /** A run of whole days ending today. */
    private static Map<LocalDate, Long> run(int days) {
        Map<LocalDate, Long> totals = new HashMap<>();
        LocalDate today = LocalDate.now();
        for (int i = 0; i < days; i++) {
            totals.put(today.minusDays(i), 10_800_000L); // a full three-hour day
        }
        return totals;
    }

    @Test
    public void sevenDaysEarnOneShield() {
        Shields.reconcile(db, run(7));
        assertEquals(1, Shields.held(db));
    }

    @Test
    public void sixDaysEarnNothing() {
        Shields.reconcile(db, run(6));
        assertEquals(0, Shields.held(db));
    }

    @Test
    public void twoShieldsAreTheMostYouCanHold() {
        Shields.reconcile(db, run(35));
        assertEquals(Shields.MAX_HELD, Shields.held(db));
    }

    @Test
    public void afterABreakTheNextSevenDaysEarnAgain() {
        // Reached 14 days once and spent both shields.
        db.setMeta("shields_paid_streak", 14);
        db.setMeta("shields_earned", 2);
        Shields.reconcile(db, run(7));
        assertEquals(0, Shields.held(db));
        // The break pulls the payout marker down to the current run.
        assertEquals(7, db.meta("shields_paid_streak", -1));

        db.setMeta("shields_day", 0);
        Shields.reconcile(db, run(14));
        assertEquals(1, Shields.held(db));
    }

    @Test
    public void reconcileRunsOnlyOncePerDay() {
        Shields.reconcile(db, run(7));
        assertEquals(1, Shields.held(db));
        // Same day again with a much longer run must not pay twice.
        Shields.reconcile(db, run(28));
        assertEquals(1, Shields.held(db));
    }
}
