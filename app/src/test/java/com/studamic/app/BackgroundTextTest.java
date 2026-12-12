package com.studamic.app;

import static org.junit.Assert.assertTrue;

import android.app.Application;

import androidx.test.core.app.ApplicationProvider;

import com.studamic.app.data.Db;
import com.studamic.app.ui.Fmt;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/**
 * Widgets, reminders and the overlay all read labels with no screen in front.
 * That path used to throw, which is what made the app crash in the background.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class BackgroundTextTest {

    @Test
    public void labelsResolveWithNoScreenAttached() {
        Application app = ApplicationProvider.getApplicationContext();
        Fmt.init(app);
        assertTrue("duration must format without a screen", Fmt.duration(90_000L).length() > 0);
        assertTrue("month label must format without a screen",
                Fmt.monthLabel(java.time.YearMonth.now()).length() > 0);
        Db db = Db.get(app);
        long subject = db.addSubject("كيمياء", 0xFF1E6BFF);
        long now = System.currentTimeMillis();
        db.addSession(subject, now - 600_000L, now, 600_000L, "free");
        db.addSession(0L, now - 1_200_000L, now - 900_000L, 300_000L, "free");
        assertTrue("subject breakdown must not crash without a screen",
                !db.perSubjectBetween(0L, now).isEmpty());
        assertTrue("session list must not crash without a screen",
                !db.recentSessions(10).isEmpty());
    }
}
