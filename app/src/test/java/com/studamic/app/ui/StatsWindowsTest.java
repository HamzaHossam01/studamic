package com.studamic.app.ui;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

import java.time.LocalDate;
import java.time.ZoneId;

/** The cards under the chart follow the picked day, and the hour axis is labelled every 3 hours. */
public class StatsWindowsTest {

    private static final ZoneId CAIRO = ZoneId.of("Africa/Cairo");

    private static long at(LocalDate day) {
        return day.atStartOfDay(CAIRO).toInstant().toEpochMilli();
    }

    @Test
    public void aSundayReadsItsOwnDayWeekAndMonth() {
        LocalDate sunday = LocalDate.of(2026, 12, 20);
        long[] w = StatsWindows.forDay(sunday, CAIRO);
        assertEquals("the day itself", at(sunday), w[0]);
        assertEquals("the day ends at midnight", at(sunday.plusDays(1)), w[1]);
        // the week starts on Saturday, the same first column the heatmap uses
        assertEquals("the week that holds Sunday", at(LocalDate.of(2026, 12, 19)), w[2]);
        assertEquals("the week ends the next Saturday", at(LocalDate.of(2026, 12, 26)), w[3]);
        assertEquals("the month that holds the day", at(LocalDate.of(2026, 12, 1)), w[4]);
        assertEquals("the month ends on the 1st", at(LocalDate.of(2027, 1, 1)), w[5]);
    }

    @Test
    public void aSaturdayOpensItsOwnWeek() {
        LocalDate saturday = LocalDate.of(2026, 12, 19);
        long[] w = StatsWindows.forDay(saturday, CAIRO);
        assertEquals(at(saturday), w[2]);
        assertEquals(at(LocalDate.of(2026, 12, 26)), w[3]);
    }

    @Test
    public void anOldDayIsMeasuredInItsOwnWeekAndMonth() {
        // 13 Dec 2026 is a Sunday in the previous week and, for a day in January, a previous
        // month: neither range may reach forward to today.
        LocalDate old = LocalDate.of(2026, 12, 13);
        long[] w = StatsWindows.forDay(old, CAIRO);
        assertEquals(at(LocalDate.of(2026, 12, 12)), w[2]);
        assertEquals(at(LocalDate.of(2026, 12, 19)), w[3]);

        LocalDate lastMonth = LocalDate.of(2026, 11, 30);
        long[] m = StatsWindows.forDay(lastMonth, CAIRO);
        assertEquals(at(LocalDate.of(2026, 11, 1)), m[4]);
        assertEquals(at(LocalDate.of(2026, 12, 1)), m[5]);
    }

    @Test
    public void hourAxisIsLabelledEveryThreeHours() {
        String[] labels = StatsWindows.hourLabels();
        assertEquals(24, labels.length);
        for (int h = 0; h < 24; h++) {
            assertEquals("hour " + h, h % 3 == 0 ? String.valueOf(h) : "", labels[h]);
        }
        assertEquals("0", labels[0]);
        assertEquals("6", labels[6]);
        assertEquals("9", labels[9]);
        assertEquals("12", labels[12]);
        assertEquals("15", labels[15]);
        assertEquals("18", labels[18]);
        assertEquals("21", labels[21]);
        assertEquals("", labels[22]);
        assertEquals("", labels[23]);
    }
}
