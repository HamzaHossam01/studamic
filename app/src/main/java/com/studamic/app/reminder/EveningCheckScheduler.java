package com.studamic.app.reminder;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;

import com.studamic.app.util.Perms;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;

/**
 * One alarm a day at eight in the evening. Everything the evening says — an exam coming up, a
 * streak about to break, a backup that is due, the week in review — is worked out when the alarm
 * fires, from what the phone holds at that moment. One alarm therefore covers all of it, and
 * adding or deleting an exam needs no rescheduling at all.
 */
public final class EveningCheckScheduler {

    /** The hour the app speaks once a day. */
    public static final int HOUR = 20;

    private static final int REQUEST_CODE = 72;

    private EveningCheckScheduler() {
    }

    private static PendingIntent pending(Context ctx) {
        Intent i = new Intent(ctx, EveningCheckReceiver.class);
        i.setAction(EveningCheckReceiver.ACTION_EVENING);
        return PendingIntent.getBroadcast(ctx, REQUEST_CODE, i,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    public static void reschedule(Context ctx) {
        AlarmManager am = (AlarmManager) ctx.getSystemService(Context.ALARM_SERVICE);
        if (am == null) {
            return;
        }
        PendingIntent pi = pending(ctx);
        am.cancel(pi);
        long at = nextTrigger();
        try {
            if (Perms.exactAlarms(ctx)) {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi);
            } else {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi);
            }
        } catch (SecurityException e) {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi);
        }
    }

    /** The next eight in the evening, tonight if it has not gone by yet. */
    public static long nextTrigger() {
        LocalDateTime now = LocalDateTime.now();
        LocalDate day = now.toLocalDate();
        LocalDateTime at = day.atTime(LocalTime.of(HOUR, 0));
        if (!at.isAfter(now)) {
            at = day.plusDays(1).atTime(LocalTime.of(HOUR, 0));
        }
        return at.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli();
    }
}
