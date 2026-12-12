package com.studamic.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.content.Context;

import androidx.test.core.app.ApplicationProvider;

import com.studamic.app.data.Prefs;
import com.studamic.app.focus.StudyWatch;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.util.LinkedHashSet;
import java.util.Set;

/** Which apps count as studying, and which never do. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class StudyWatchTest {

    private Context ctx() {
        return ApplicationProvider.getApplicationContext();
    }

    @Test
    public void ownAppAlwaysCounts() {
        assertTrue(StudyWatch.countsAsStudy(ctx(), "com.studamic.app"));
    }

    @Test
    public void socialAndGamesNeverCount() {
        assertFalse(StudyWatch.countsAsStudy(ctx(), "com.instagram.android"));
        assertFalse(StudyWatch.countsAsStudy(ctx(), "com.zhiliaoapp.musically"));
        assertFalse(StudyWatch.countsAsStudy(ctx(), "com.google.android.youtube"));
        assertFalse(StudyWatch.countsAsStudy(ctx(), "com.dts.freefireth"));
    }

    @Test
    public void systemScreensNeverCount() {
        assertFalse(StudyWatch.countsAsStudy(ctx(), "com.android.systemui"));
        assertFalse(StudyWatch.countsAsStudy(ctx(), "com.android.launcher"));
    }

    @Test
    public void allowedAppsCountAndOthersDoNot() {
        Prefs prefs = new Prefs(ctx());
        Set<String> allowed = new LinkedHashSet<>();
        allowed.add("com.google.android.apps.docs");
        prefs.setAllowedPackages(allowed);
        assertTrue(StudyWatch.countsAsStudy(ctx(), "com.google.android.apps.docs"));
        assertFalse(StudyWatch.countsAsStudy(ctx(), "com.example.notes"));
    }

    @Test
    public void emptyPackageIsNotStudying() {
        assertFalse(StudyWatch.countsAsStudy(ctx(), ""));
        assertFalse(StudyWatch.countsAsStudy(ctx(), null));
        assertEquals(0, StudyWatch.todayMinutes(ctx()));
    }
}
