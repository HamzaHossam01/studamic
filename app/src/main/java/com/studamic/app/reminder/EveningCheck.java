package com.studamic.app.reminder;

import android.content.Context;

import com.studamic.app.R;
import com.studamic.app.data.Db;
import com.studamic.app.data.Prefs;
import com.studamic.app.ui.Fmt;
import com.studamic.app.util.Notifications;
import com.studamic.app.util.Streak;

import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * What the app says at eight in the evening, worked out from the phone as it is at that moment:
 * exams a week, three days or one day away, a streak that a quiet day would break, a backup that
 * has not been made lately, and the week's numbers on Saturday. Each one speaks only when it has
 * something true to say, so a good evening is a silent one.
 */
public final class EveningCheck {

    /** An exam closer than this many days is worth a nudge. */
    private static final int[] EXAM_LEADS = {7, 3, 1};

    private static final long DAY_MS = 24L * 60L * 60L * 1000L;

    private EveningCheck() {
    }

    public static void run(Context ctx) {
        Notifications.ensureChannels(ctx);
        Db db = Db.get(ctx);
        Prefs prefs = new Prefs(ctx);
        LocalDate today = LocalDate.now();
        sayExams(ctx, db, today);
        sayStreak(ctx, db, today);
        sayBackup(ctx, prefs);
        sayWeek(ctx, db, prefs, today);
    }

    // ------------------------------------------------------------------ exams

    private static void sayExams(Context ctx, Db db, LocalDate today) {
        List<Db.Exam> exams = db.exams();
        if (exams.isEmpty()) {
            return;
        }
        for (int lead : EXAM_LEADS) {
            List<String> names = new ArrayList<>();
            for (Db.Exam exam : exams) {
                LocalDate day = Instant.ofEpochMilli(exam.dateMs)
                        .atZone(ZoneId.systemDefault()).toLocalDate();
                long days = ChronoUnit.DAYS.between(today, day);
                if (days == lead) {
                    names.add(examName(exam));
                }
            }
            if (names.isEmpty()) {
                continue;
            }
            String joined = join(ctx, names);
            String text;
            if (lead == 1) {
                text = names.size() == 1
                        ? ctx.getString(R.string.notif_exam_tomorrow, joined)
                        : ctx.getString(R.string.notif_exams_tomorrow, joined);
            } else {
                String days = Fmt.localizeDigits(String.valueOf(lead));
                text = names.size() == 1
                        ? ctx.getString(R.string.notif_exam_days, joined, days)
                        : ctx.getString(R.string.notif_exams_days, joined, days);
            }
            Notifications.post(ctx, idFor(lead), Notifications.CHANNEL_REMINDERS,
                    ctx.getString(R.string.notif_exam_title), text);
        }
    }

    private static int idFor(int lead) {
        if (lead == 1) {
            return Notifications.ID_EXAM_TOMORROW;
        }
        return lead == 3 ? Notifications.ID_EXAM_SOON : Notifications.ID_EXAM_WEEK;
    }

    private static String examName(Db.Exam exam) {
        String title = exam.title == null ? "" : exam.title.trim();
        if (!title.isEmpty()) {
            return title;
        }
        return exam.subjectName == null ? "" : exam.subjectName;
    }

    /** "A، B وC" in Arabic, "A, B and C" in English: the last pair reads as one phrase. */
    private static String join(Context ctx, List<String> names) {
        if (names.size() == 1) {
            return names.get(0);
        }
        StringBuilder text = new StringBuilder();
        for (int i = 0; i < names.size(); i++) {
            if (i > 0) {
                text.append(i == names.size() - 1
                        ? ctx.getString(R.string.list_and) : ctx.getString(R.string.list_comma));
            }
            text.append(names.get(i));
        }
        return text.toString();
    }

    // ----------------------------------------------------------------- streak

    private static void sayStreak(Context ctx, Db db, LocalDate today) {
        Map<LocalDate, Long> totals = db.dailyTotals();
        Set<String> protectedDays = db.protectedDays();
        int streak = Streak.current(db, totals, protectedDays);
        if (streak < 2) {
            return;
        }
        long goal = Streak.goalMs(db);
        long done = totals.containsKey(today) ? totals.get(today) : 0L;
        if (done >= goal / 2) {
            return;
        }
        if (protectedDays.contains(today.toString())) {
            return;
        }
        Notifications.post(ctx, Notifications.ID_STREAK, Notifications.CHANNEL_REMINDERS,
                ctx.getString(R.string.notif_streak_title),
                ctx.getString(R.string.notif_streak_text, Fmt.localizeDigits(String.valueOf(streak))));
    }

    // ----------------------------------------------------------------- backup

    private static void sayBackup(Context ctx, Prefs prefs) {
        if (prefs.driveAuto()) {
            return;
        }
        String mode = prefs.backupReminder();
        long period;
        if ("daily".equals(mode)) {
            period = DAY_MS;
        } else if ("weekly".equals(mode)) {
            period = 7L * DAY_MS;
        } else {
            return;
        }
        long last = prefs.lastBackupAt();
        long now = System.currentTimeMillis();
        if (last > 0L && now - last < period) {
            return;
        }
        Notifications.post(ctx, Notifications.ID_BACKUP, Notifications.CHANNEL_REMINDERS,
                ctx.getString(R.string.notif_backup_title),
                ctx.getString(R.string.notif_backup_text));
    }

    // ------------------------------------------------------------------- week

    private static void sayWeek(Context ctx, Db db, Prefs prefs, LocalDate today) {
        if (!prefs.weeklyReport()) {
            return;
        }
        if (today.getDayOfWeek() != DayOfWeek.SATURDAY) {
            return;
        }
        ZoneId zone = ZoneId.systemDefault();
        long from = today.minusDays(6).atStartOfDay(zone).toInstant().toEpochMilli();
        long to = today.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli();
        List<Db.Session> sessions = db.sessionsBetween(from, to);
        if (sessions.isEmpty()) {
            return;
        }
        long total = 0L;
        Map<String, Long> bySubject = new LinkedHashMap<>();
        for (Db.Session session : sessions) {
            total += session.durationMs;
            String name = session.subjectName == null || session.subjectName.trim().isEmpty()
                    ? ctx.getString(R.string.sky_star_free) : session.subjectName;
            Long before = bySubject.get(name);
            bySubject.put(name, (before == null ? 0L : before) + session.durationMs);
        }
        String top = null;
        long topMs = 0L;
        for (Map.Entry<String, Long> entry : bySubject.entrySet()) {
            if (entry.getValue() > topMs) {
                top = entry.getKey();
                topMs = entry.getValue();
            }
        }
        String hours = Fmt.duration(total);
        String count = Fmt.localizeDigits(String.valueOf(sessions.size()));
        String text = top == null
                ? ctx.getString(R.string.notif_weekly_text, hours, count)
                : ctx.getString(R.string.notif_weekly_text_subject, hours, count, top);
        Notifications.post(ctx, Notifications.ID_WEEKLY, Notifications.CHANNEL_REMINDERS,
                ctx.getString(R.string.notif_weekly_title), text);
    }
}
