package com.studamic.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import android.content.Context;

import com.studamic.app.backup.BackupUtil;
import com.studamic.app.data.Db;
import com.studamic.app.data.Prefs;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;

/** A phone's whole life goes into the file and comes back out of it. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class BackupRoundTripTest {

    private void wipe(Db db) {
        for (String table : new String[]{"sessions", "tasks", "cards", "exams", "attendance",
                "subject_plans", "protected_days", "subjects"}) {
            db.getWritableDatabase().delete(table, null, null);
        }
    }

    @Test
    public void everythingComesBack() throws Exception {
        Context ctx = RuntimeEnvironment.getApplication();
        Db db = Db.get(ctx);
        wipe(db);

        long math = db.addSubject("رياضيات", 0xFF1E6BFF);
        long now = 1797088000000L;
        db.addSession(math, now - 3_600_000L, now, 3_600_000L, "free", "نية", -1L, 2, 60_000L, 42);
        db.addTask("2026-12-12", "اقرا الفصل التالت", 30, 0);
        db.addCard(math, "سؤال", "جواب");
        db.setWeeklyMinutes(math, 300);
        db.addExam(math, "امتحان الرياضيات", now + 86_400_000L, 2);
        db.setAttendance(math, "2026-12-11", "present");
        db.protectDay("2026-12-10");

        Prefs prefs = new Prefs(ctx);
        prefs.setProfileName("حمزة");
        prefs.setFrameId("frame_dev");
        prefs.setCloudGroup("group_1");

        ByteArrayOutputStream out = new ByteArrayOutputStream();
        BackupUtil.writeJson(ctx, out);
        assertTrue("backup should not be empty", out.size() > 100);

        try (java.io.FileOutputStream sample = new java.io.FileOutputStream("/tmp/backup-sample.json")) {
            sample.write(out.toByteArray());
        }

        wipe(db);
        assertEquals(0, Db.get(ctx).allSessions().size());

        int added = BackupUtil.restore(ctx, new ByteArrayInputStream(out.toByteArray()));
        assertTrue(added > 0);

        Db back = Db.get(ctx);
        assertEquals("sessions", 1, back.allSessions().size());
        assertEquals("points travel with the session", 42, back.pointsTotal());
        assertEquals("subjects", 1, back.subjects().size());
        assertEquals("weekly plan", 300, back.weeklyMinutes(back.subjectIdByName("رياضيات")));
        assertEquals("cards", 1, back.cards(back.subjectIdByName("رياضيات")).size());
        assertEquals("exams", 1, back.exams().size());
        assertEquals("tasks", 1, back.allTasks().size());
        assertEquals("protected day", 1, back.protectedDays().size());

        Prefs after = new Prefs(ctx);
        assertEquals("حمزة", after.profileName());
        assertEquals("frame_dev", after.frameId());
        assertEquals("group_1", after.cloudGroup());
    }
}
