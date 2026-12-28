package com.studamic.app.reminder;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.robolectric.Shadows.shadowOf;

import android.Manifest;
import android.app.Application;
import android.app.Notification;
import android.app.NotificationManager;
import android.content.Context;

import androidx.test.core.app.ApplicationProvider;

import com.studamic.app.R;
import com.studamic.app.data.Db;
import com.studamic.app.data.Prefs;
import com.studamic.app.ui.Fmt;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;

/** Eight in the evening says the true thing, and says nothing when there is nothing to say. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class EveningCheckTest {

    private Context ctx;
    private Db db;
    private Prefs prefs;

    @Before
    public void setUp() {
        ctx = ApplicationProvider.getApplicationContext();
        shadowOf((Application) ctx).grantPermissions(Manifest.permission.POST_NOTIFICATIONS);
        db = Db.get(ctx);
        // a phone that has never studied anything, whatever ran before this test
        db.getWritableDatabase().delete("exams", null, null);
        db.getWritableDatabase().delete("sessions", null, null);
        prefs = new Prefs(ctx);
        prefs.setBackupReminder("off");
        prefs.setWeeklyReport(false);
    }

    private NotificationManager notificationManager() {
        return (NotificationManager) ctx.getSystemService(Context.NOTIFICATION_SERVICE);
    }

    private List<Notification> posted() {
        return new ArrayList<>(shadowOf(notificationManager()).getAllNotifications());
    }

    private List<String> titles() {
        List<String> out = new ArrayList<>();
        for (Notification n : posted()) {
            out.add(String.valueOf(n.extras.getCharSequence(Notification.EXTRA_TITLE)));
        }
        return out;
    }

    private List<String> texts() {
        List<String> out = new ArrayList<>();
        for (Notification n : posted()) {
            out.add(String.valueOf(n.extras.getCharSequence(Notification.EXTRA_TEXT)));
        }
        return out;
    }

    private long noon(LocalDate day) {
        return day.atTime(12, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli();
    }

    private long at(LocalDate day) {
        return day.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli();
    }

    @Test
    public void anExamThreeDaysAwayIsNamed() {
        long subject = db.addSubject("Math", 0xFF1E6BFF);
        db.addExam(subject, "Algebra", at(LocalDate.now().plusDays(3)), 4);

        EveningCheck.run(ctx);

        assertTrue(titles().contains(ctx.getString(R.string.notif_exam_title)));
        String expected = ctx.getString(R.string.notif_exam_days, "Algebra",
                Fmt.localizeDigits("3"));
        assertTrue("posted: " + texts(), texts().contains(expected));
    }

    @Test
    public void twoExamsOnTheSameEveningArriveAsOneLine() {
        long subject = db.addSubject("Math", 0xFF1E6BFF);
        db.addExam(subject, "Algebra", at(LocalDate.now().plusDays(1)), 4);
        db.addExam(subject, "Geometry", at(LocalDate.now().plusDays(1)), 2);

        EveningCheck.run(ctx);

        boolean found = false;
        for (String text : texts()) {
            if (text.contains("Algebra") && text.contains("Geometry")) {
                found = true;
            }
        }
        assertTrue("posted: " + texts(), found);
    }

    @Test
    public void anExamEightDaysAwaySaysNothing() {
        long subject = db.addSubject("Math", 0xFF1E6BFF);
        db.addExam(subject, "Algebra", at(LocalDate.now().plusDays(8)), 4);

        EveningCheck.run(ctx);

        assertFalse(titles().contains(ctx.getString(R.string.notif_exam_title)));
    }

    @Test
    public void aStreakIsNotNaggedWhenHalfTheGoalIsAlreadyDone() {
        long subject = db.addSubject("Math", 0xFF1E6BFF);
        long goal = com.studamic.app.util.Streak.goalMs(db);
        long yesterday = noon(LocalDate.now().minusDays(1));
        long earlier = noon(LocalDate.now().minusDays(2));
        db.addSession(subject, yesterday, yesterday + goal, goal, "free");
        db.addSession(subject, earlier, earlier + goal, goal, "free");
        long today = noon(LocalDate.now());
        db.addSession(subject, today, today + goal / 2L, goal / 2L, "free");

        EveningCheck.run(ctx);

        assertFalse(titles().contains(ctx.getString(R.string.notif_streak_title)));
    }

    @Test
    public void aStreakIsNaggedWhenTheDayIsStillEmpty() {
        long subject = db.addSubject("Math", 0xFF1E6BFF);
        long goal = com.studamic.app.util.Streak.goalMs(db);
        long yesterday = noon(LocalDate.now().minusDays(1));
        long earlier = noon(LocalDate.now().minusDays(2));
        db.addSession(subject, yesterday, yesterday + goal, goal, "free");
        db.addSession(subject, earlier, earlier + goal, goal, "free");

        EveningCheck.run(ctx);

        assertTrue(titles().contains(ctx.getString(R.string.notif_streak_title)));
    }

    @Test
    public void theBackupNudgeIsSilentWhileAutomaticBackupRuns() {
        prefs.setBackupReminder("daily");
        prefs.setDriveAuto(true);

        EveningCheck.run(ctx);

        assertFalse(titles().contains(ctx.getString(R.string.notif_backup_title)));
        prefs.setDriveAuto(false);
    }

    @Test
    public void theBackupNudgeSpeaksWhenABackupIsOverdue() {
        prefs.setBackupReminder("daily");
        prefs.setDriveAuto(false);
        prefs.setLastBackupAt(System.currentTimeMillis() - 3L * 24L * 3_600_000L);

        EveningCheck.run(ctx);

        assertTrue(titles().contains(ctx.getString(R.string.notif_backup_title)));
    }

    @Test
    public void theBackupNudgeStaysQuietRightAfterABackup() {
        prefs.setBackupReminder("daily");
        prefs.setDriveAuto(false);
        prefs.setLastBackupAt(System.currentTimeMillis() - 3_600_000L);

        EveningCheck.run(ctx);

        assertFalse(titles().contains(ctx.getString(R.string.notif_backup_title)));
    }

    @Test
    public void theEveningAlarmIsAlwaysAheadOfNowAndAtEight() {
        long next = EveningCheckScheduler.nextTrigger();
        long now = System.currentTimeMillis();
        assertTrue(next > now);
        assertEquals(EveningCheckScheduler.HOUR, java.time.Instant.ofEpochMilli(next)
                .atZone(ZoneId.systemDefault()).getHour());
    }
}
