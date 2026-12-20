package com.studamic.app.ui;

import java.time.LocalDate;
import java.time.ZoneId;

/**
 * The ranges the three cards under the chart read, and the labels on the chart's hour axis.
 *
 * <p>With a day picked in the calendar the cards read that day, the week it falls in and the
 * month it falls in; with nothing picked they read today, this week and this month. Keeping the
 * arithmetic here means the numbers can be tested without a screen.</p>
 *
 * <p>The week starts on Saturday, the same first column the heatmap and the trend chart use
 * ({@link Fmt#weekdayColumn(LocalDate)}).</p>
 */
public final class StatsWindows {

    /** The hour axis is labelled every three hours: 0, 3, 6 ... 21. */
    public static final int HOUR_LABEL_EVERY = 3;

    private StatsWindows() {
    }

    /**
     * Six instants, in order: the start and end of the day, of its week and of its month.
     * Ends are exclusive, the way the session queries read them.
     */
    public static long[] forDay(LocalDate day, ZoneId zone) {
        long dayFrom = day.atStartOfDay(zone).toInstant().toEpochMilli();
        long dayTo = day.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli();
        LocalDate weekStart = HeatmapView.weekStartOf(day);
        long weekFrom = weekStart.atStartOfDay(zone).toInstant().toEpochMilli();
        long weekTo = weekStart.plusDays(7).atStartOfDay(zone).toInstant().toEpochMilli();
        LocalDate monthStart = day.withDayOfMonth(1);
        long monthFrom = monthStart.atStartOfDay(zone).toInstant().toEpochMilli();
        long monthTo = monthStart.plusMonths(1).atStartOfDay(zone).toInstant().toEpochMilli();
        return new long[]{dayFrom, dayTo, weekFrom, weekTo, monthFrom, monthTo};
    }

    /** Twenty four labels, one per hour, with a number every three hours and blanks between. */
    public static String[] hourLabels() {
        String[] labels = new String[24];
        for (int h = 0; h < 24; h++) {
            labels[h] = h % HOUR_LABEL_EVERY == 0 ? String.valueOf(h) : "";
        }
        return labels;
    }
}
