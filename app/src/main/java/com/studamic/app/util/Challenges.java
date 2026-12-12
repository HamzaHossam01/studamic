package com.studamic.app.util;

import android.content.Context;

import com.studamic.app.R;
import com.studamic.app.data.Db;
import com.studamic.app.data.Prefs;
import com.studamic.app.ui.Fmt;

import java.time.LocalDate;
import java.time.ZoneId;

/** The monthly challenge and the season title: both come from the person's own hours. */
public final class Challenges {

    /** Hours in a season needed for that season's title. */
    public static final int SEASON_HOURS = 40;

    private Challenges() {
    }

    private static long startOf(LocalDate day) {
        return day.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli();
    }

    /** Hours studied from the first of this month up to now. */
    public static long monthHours(Context ctx) {
        LocalDate today = LocalDate.now();
        LocalDate first = today.withDayOfMonth(1);
        return Db.get(ctx).totalBetween(startOf(first), startOf(today.plusDays(1))) / 3_600_000L;
    }

    /** The month's target: the daily goal, every day of the month. */
    public static int monthTargetHours(Context ctx) {
        int perDay = new Prefs(ctx).goalHours();
        if (perDay <= 0) {
            perDay = 2;
        }
        return perDay * LocalDate.now().lengthOfMonth();
    }

    public static int monthPercent(Context ctx) {
        int target = monthTargetHours(ctx);
        if (target <= 0) {
            return 0;
        }
        return (int) Math.min(100, monthHours(ctx) * 100 / target);
    }

    /** 0 winter, 1 spring, 2 summer, 3 autumn. */
    public static int season(LocalDate day) {
        int month = day.getMonthValue();
        if (month == 12 || month <= 2) {
            return 0;
        }
        if (month <= 5) {
            return 1;
        }
        if (month <= 8) {
            return 2;
        }
        return 3;
    }

    public static LocalDate seasonStart(LocalDate day) {
        int season = season(day);
        int year = day.getYear();
        switch (season) {
            case 0:
                return LocalDate.of(day.getMonthValue() == 12 ? year : year - 1, 12, 1);
            case 1:
                return LocalDate.of(year, 3, 1);
            case 2:
                return LocalDate.of(year, 6, 1);
            default:
                return LocalDate.of(year, 9, 1);
        }
    }

    public static long seasonHours(Context ctx) {
        LocalDate today = LocalDate.now();
        return Db.get(ctx).totalBetween(startOf(seasonStart(today)), startOf(today.plusDays(1)))
                / 3_600_000L;
    }

    public static int seasonTitleRes(int season) {
        switch (season) {
            case 0:
                return R.string.season_winter;
            case 1:
                return R.string.season_spring;
            case 2:
                return R.string.season_summer;
            default:
                return R.string.season_autumn;
        }
    }

    public static String monthLine(Context ctx) {
        return ctx.getString(R.string.challenge_month,
                Fmt.num((int) monthHours(ctx)), Fmt.num(monthTargetHours(ctx)));
    }

    public static String seasonLine(Context ctx) {
        int season = season(LocalDate.now());
        long hours = seasonHours(ctx);
        String title = ctx.getString(seasonTitleRes(season));
        if (hours >= SEASON_HOURS) {
            return ctx.getString(R.string.season_earned, title);
        }
        return ctx.getString(R.string.season_remaining,
                Fmt.num((int) (SEASON_HOURS - hours)), title);
    }
}
