package com.studamic.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.studamic.app.data.Db;
import com.studamic.app.util.Calls;
import com.studamic.app.util.DailyBadges;
import com.studamic.app.util.Ladder;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.Map;

/** The rules behind the ladder, the daily badges, the title and the bonus bookkeeping. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class NudgeRulesTest {

    @Test
    public void ladderSteps() {
        long hour = 3_600_000L;
        assertEquals(0, Ladder.reached(0));
        assertEquals(0, Ladder.reached(499 * hour));
        assertEquals(1, Ladder.reached(500 * hour));
        assertEquals(2, Ladder.reached(1_000 * hour));
        assertEquals(3, Ladder.reached(2_000 * hour));
        assertEquals(4, Ladder.reached(4_000 * hour));
        assertEquals(5, Ladder.reached(10_000 * hour));
        assertEquals(1_000, Ladder.nextHours(600 * hour));
        assertEquals(10_000, Ladder.nextHours(20_000 * hour));
    }

    @Test
    public void dailyBadgeCounts() {
        Map<LocalDate, Long> days = new HashMap<>();
        long hour = 3_600_000L;
        days.put(LocalDate.now(), 7 * hour);
        days.put(LocalDate.now().minusDays(1), 11 * hour);
        days.put(LocalDate.now().minusDays(2), 3 * hour);
        assertEquals(2, DailyBadges.times(days, 0));
        assertEquals(2, DailyBadges.times(days, 1));
        assertEquals(1, DailyBadges.times(days, 2));
        assertEquals(1, DailyBadges.times(days, 3));
        assertTrue(DailyBadges.reachedToday(days, 0));
        assertFalse(DailyBadges.reachedToday(days, 3));
    }

    @Test
    public void titleTiers() {
        assertEquals(0, Calls.tier(0));
        assertEquals(1, Calls.tier(1));
        assertEquals(2, Calls.tier(3));
        assertEquals(3, Calls.tier(10));
        assertEquals(5, Calls.tier(50));
        assertEquals(1, Calls.nextTierAt(0));
        assertEquals(50, Calls.nextTierAt(30));
    }

    @Test
    public void bonusPaysOncePerPairPerDay() {
        Db db = Db.get(RuntimeEnvironment.getApplication());
        String key = "2026-12-13|friendA";
        assertTrue(db.creditBonus(key, System.currentTimeMillis(), 20));
        assertFalse("a second invitation from the same friend the same day must pay nothing",
                db.creditBonus(key, System.currentTimeMillis(), 20));
        assertTrue(db.creditBonus("2026-12-13|friendB", System.currentTimeMillis(), 20));
        assertTrue(db.creditBonus("2026-12-14|friendA", System.currentTimeMillis(), 20));
        assertEquals(3, db.answeredInvites());
    }
}
