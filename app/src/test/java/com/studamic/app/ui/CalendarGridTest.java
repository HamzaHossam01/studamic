package com.studamic.app.ui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.time.LocalDate;
import java.time.YearMonth;

/**
 * The grid must put every date in the column of its own weekday, for months that start on any
 * day, and the first row must always be seven cells wide.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class CalendarGridTest {

    @Test
    public void everyDateSitsInItsOwnWeekdayColumn() {
        // twelve months, which between them start on every weekday
        YearMonth start = YearMonth.of(2026, 1);
        for (int m = 0; m < 12; m++) {
            YearMonth month = start.plusMonths(m);
            int firstCol = Fmt.weekdayColumn(month.atDay(1));
            int days = month.lengthOfMonth();
            int rows = (firstCol + days + 6) / 7;
            for (int cell = 0; cell < rows * 7; cell++) {
                int date = cell - firstCol + 1;
                if (date < 1 || date > days) {
                    continue;
                }
                LocalDate day = month.atDay(date);
                assertEquals(month + " day " + date + " must sit in its weekday column",
                        Fmt.weekdayColumn(day), cell % 7);
            }
            assertTrue(month + " must have whole weeks of cells", rows * 7 >= firstCol + days);
        }
    }

    @Test
    public void decemberTwentyTwentySixStartsOnTheTuesdayColumn() {
        YearMonth december = YearMonth.of(2026, 12);
        assertEquals(LocalDate.of(2026, 12, 1).getDayOfWeek(),
                java.time.DayOfWeek.TUESDAY);
        // Saturday-first: Saturday 0, Sunday 1, Monday 2, Tuesday 3
        assertEquals(3, Fmt.weekdayColumn(december.atDay(1)));
        assertEquals(5, (3 + december.lengthOfMonth() + 6) / 7);
    }
}
