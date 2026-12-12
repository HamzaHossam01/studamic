package com.studamic.app.util;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

public class StreakTest {

    private static Map<LocalDate, Long> days(LocalDate... dates) {
        Map<LocalDate, Long> out = new HashMap<>();
        for (LocalDate d : dates) {
            out.put(d, 60_000L);
        }
        return out;
    }

    @Test
    public void emptyHistoryHasNoStreak() {
        assertEquals(0, Streak.current(new HashMap<>(), new HashSet<>()));
        assertEquals(0, Streak.longest(new HashMap<>(), new HashSet<>()));
    }

    @Test
    public void todayOnlyIsOneDay() {
        Map<LocalDate, Long> totals = days(LocalDate.now());
        assertEquals(1, Streak.current(totals, new HashSet<>()));
    }

    @Test
    public void yesterdayCountsBecauseTodayIsNotOverYet() {
        Map<LocalDate, Long> totals = days(LocalDate.now().minusDays(1), LocalDate.now().minusDays(2));
        assertEquals(2, Streak.current(totals, new HashSet<>()));
    }

    @Test
    public void aMissedDayBreaksTheCurrentStreak() {
        Map<LocalDate, Long> totals = days(
                LocalDate.now().minusDays(2), LocalDate.now().minusDays(3), LocalDate.now().minusDays(4));
        assertEquals(0, Streak.current(totals, new HashSet<>()));
    }

    @Test
    public void aProtectedDayKeepsTheStreakAlive() {
        LocalDate today = LocalDate.now();
        Map<LocalDate, Long> totals = days(today, today.minusDays(2), today.minusDays(3));
        Set<String> protectedDays = new HashSet<>();
        protectedDays.add(today.minusDays(1).toString());
        assertEquals(4, Streak.current(totals, protectedDays));
    }

    @Test
    public void zeroMinutesOnADayDoesNotCount() {
        LocalDate today = LocalDate.now();
        Map<LocalDate, Long> totals = new HashMap<>();
        totals.put(today, 0L);
        assertEquals(0, Streak.current(totals, new HashSet<>()));
    }

    @Test
    public void longestFindsTheBestRunInTheMiddle() {
        LocalDate base = LocalDate.now().minusDays(30);
        Map<LocalDate, Long> totals = new HashMap<>();
        for (int i = 0; i < 3; i++) {
            totals.put(base.plusDays(i), 60_000L);
        }
        for (int i = 10; i < 16; i++) {
            totals.put(base.plusDays(i), 60_000L);
        }
        assertEquals(6, Streak.longest(totals, new HashSet<>()));
    }

    @Test
    public void longestIsNotCappedAtFourHundredDays() {
        LocalDate start = LocalDate.now().minusDays(500);
        Map<LocalDate, Long> totals = new HashMap<>();
        for (int i = 0; i < 450; i++) {
            totals.put(start.plusDays(i), 60_000L);
        }
        assertEquals(450, Streak.longest(totals, new HashSet<>()));
    }

    @Test
    public void protectedDaysCountTowardsTheLongestRun() {
        LocalDate base = LocalDate.now().minusDays(10);
        Map<LocalDate, Long> totals = new HashMap<>();
        totals.put(base, 60_000L);
        totals.put(base.plusDays(2), 60_000L);
        Set<String> protectedDays = new HashSet<>();
        protectedDays.add(base.plusDays(1).toString());
        assertEquals(3, Streak.longest(totals, protectedDays));
    }
}
