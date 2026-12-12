package com.studamic.app.reminder;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;

import com.studamic.app.data.Prefs;
import com.studamic.app.util.Perms;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;

/** Keeps exactly one study reminder alarm scheduled, or none when reminders are off. */
public final class ReminderScheduler {

    private static final int REQUEST_CODE = 71;

    private ReminderScheduler() {
    }

    private static PendingIntent pending(Context ctx) {
        Intent i = new Intent(ctx, ReminderReceiver.class);
        i.setAction(ReminderReceiver.ACTION_REMIND);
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
        Prefs prefs = new Prefs(ctx);
        if (!prefs.remindersEnabled()) {
            return;
        }
        long at = nextTrigger(prefs);
        if (at <= 0L) {
            return;
        }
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

    /**
     * Bit for a weekday in the settings mask. The day chips are laid out
     * Sunday first (Fmt.weekdayHeaders), so Sunday owns bit 0 and Saturday bit 6.
     */
    static int dayBit(java.time.DayOfWeek day) {
        return day.getValue() % 7;
    }

    static long nextTrigger(Prefs prefs) {
        LocalDateTime now = LocalDateTime.now();
        LocalTime time = LocalTime.of(prefs.reminderHour(), prefs.reminderMinute());
        int mask = prefs.reminderDays();
        for (int i = 0; i < 8; i++) {
            LocalDate day = now.toLocalDate().plusDays(i);
            int bit = dayBit(day.getDayOfWeek());
            if ((mask & (1 << bit)) == 0) {
                continue;
            }
            LocalDateTime candidate = day.atTime(time);
            if (candidate.isAfter(now)) {
                return candidate.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli();
            }
        }
        return 0L;
    }
}
