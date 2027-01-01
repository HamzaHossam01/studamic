package com.studamic.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import static org.robolectric.Shadows.shadowOf;

import android.app.Dialog;
import android.os.Looper;

import com.studamic.app.data.Prefs;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowDialog;

/** A clean install must see the profile sheet exactly once, and never behind onboarding. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, qualifiers = "w390dp-h844dp-xxhdpi")
public class ProfileSheetOnceTest {

    private void idle() {
        shadowOf(Looper.getMainLooper()).idle();
    }

    /** The sheet waits for the window to take focus, so the clock has to move for it to appear. */
    private void settle() {
        shadowOf(Looper.getMainLooper()).idleFor(java.time.Duration.ofMillis(600));
    }

    @Test
    public void freshInstallDefaultsToNotAsked() {
        Prefs prefs = new Prefs(RuntimeEnvironment.getApplication());
        assertFalse("a fresh install must not think it already asked", prefs.profileAsked());
    }

    @Test
    public void shownOnceThenNeverAgain() {
        Prefs prefs = new Prefs(RuntimeEnvironment.getApplication());
        prefs.setOnboardingDone(true);
        assertFalse(prefs.profileAsked());

        // The update check is not what this test is about: mark it as just done so it stays quiet.
        prefs.setUpdateCheckedAt(System.currentTimeMillis());
        prefs.setUpdateReminderShownAt(System.currentTimeMillis());
        int before = ShadowDialog.getShownDialogs().size();
        Robolectric.buildActivity(MainActivity.class).setup();
        idle();
        settle();
        assertEquals("the sheet must open on the first launch after a clean install",
                before + 1, ShadowDialog.getShownDialogs().size());
        Dialog sheet = ShadowDialog.getLatestDialog();
        assertNotNull(sheet);
        assertTrue(sheet.isShowing());

        sheet.dismiss();
        idle();
        assertTrue("closing it must remember the answer", prefs.profileAsked());

        int afterFirst = ShadowDialog.getShownDialogs().size();
        Robolectric.buildActivity(MainActivity.class).setup();
        idle();
        settle();
        assertEquals("it must not come back on a later launch",
                afterFirst, ShadowDialog.getShownDialogs().size());
    }

    @Test
    public void waitsForOnboardingToFinish() {
        Prefs prefs = new Prefs(RuntimeEnvironment.getApplication());
        assertFalse(prefs.onboardingDone());

        // The update check is not what this test is about: mark it as just done so it stays quiet.
        prefs.setUpdateCheckedAt(System.currentTimeMillis());
        prefs.setUpdateReminderShownAt(System.currentTimeMillis());
        int before = ShadowDialog.getShownDialogs().size();
        ActivityController<MainActivity> controller =
                Robolectric.buildActivity(MainActivity.class).setup();
        idle();
        settle();
        assertEquals("it must not appear behind onboarding",
                before, ShadowDialog.getShownDialogs().size());

        prefs.setOnboardingDone(true);
        controller.pause().resume();
        idle();
        settle();
        assertEquals("it must appear once onboarding is done",
                before + 1, ShadowDialog.getShownDialogs().size());
    }
}
