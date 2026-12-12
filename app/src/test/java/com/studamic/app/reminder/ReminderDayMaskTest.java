package com.studamic.app.reminder;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

import java.time.DayOfWeek;

public class ReminderDayMaskTest {

    @Test
    public void sundayIsBitZeroLikeTheFirstDayChip() {
        assertEquals(0, ReminderScheduler.dayBit(DayOfWeek.SUNDAY));
    }

    @Test
    public void mondayThroughSaturdayFollowInOrder() {
        assertEquals(1, ReminderScheduler.dayBit(DayOfWeek.MONDAY));
        assertEquals(2, ReminderScheduler.dayBit(DayOfWeek.TUESDAY));
        assertEquals(3, ReminderScheduler.dayBit(DayOfWeek.WEDNESDAY));
        assertEquals(4, ReminderScheduler.dayBit(DayOfWeek.THURSDAY));
        assertEquals(5, ReminderScheduler.dayBit(DayOfWeek.FRIDAY));
        assertEquals(6, ReminderScheduler.dayBit(DayOfWeek.SATURDAY));
    }

    @Test
    public void everyDayOfTheWeekHasItsOwnBit() {
        boolean[] seen = new boolean[7];
        for (DayOfWeek day : DayOfWeek.values()) {
            int bit = ReminderScheduler.dayBit(day);
            assertEquals(false, seen[bit]);
            seen[bit] = true;
        }
    }
}
