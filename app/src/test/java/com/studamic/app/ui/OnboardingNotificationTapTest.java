package com.studamic.app.ui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import static org.robolectric.Shadows.shadowOf;

import android.app.Dialog;
import android.os.Looper;

import com.studamic.app.R;
import com.studamic.app.data.Prefs;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowDialog;

/** The notification tap asks the phone, and never puts its own window over the phone's dialog. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, qualifiers = "ar-rEG-w390dp-h844dp-xhdpi")
public class OnboardingNotificationTapTest {

    private OnboardingActivity open() {
        new Prefs(androidx.test.core.app.ApplicationProvider.getApplicationContext())
                .setLanguageTag("ar");
        OnboardingActivity activity = Robolectric.buildActivity(OnboardingActivity.class)
                .setup().get();
        shadowOf(Looper.getMainLooper()).idle();
        return activity;
    }

    @Test
    public void theTapDoesNotOpenOurOwnWindowOverTheRequest() {
        OnboardingActivity activity = open();
        int before = ShadowDialog.getShownDialogs().size();
        activity.findViewById(R.id.btn_notif).performClick();
        shadowOf(Looper.getMainLooper()).idle();
        shadowOf(Looper.getMainLooper()).idleFor(java.time.Duration.ofSeconds(3));
        assertEquals("nothing of ours covers the phone's own permission dialog",
                before, ShadowDialog.getShownDialogs().size());
    }

    @Test
    public void theHelpWindowSaysWhereTheSwitchIs() {
        OnboardingActivity activity = open();
        activity.showNotificationHelp();
        shadowOf(Looper.getMainLooper()).idle();
        Dialog dialog = ShadowDialog.getLatestDialog();
        assertNotNull("the help window opens", dialog);
        assertTrue(dialog.isShowing());
        androidx.appcompat.app.AlertDialog alert = (androidx.appcompat.app.AlertDialog) dialog;
        assertNotNull("and it offers the way to the settings",
                alert.getButton(android.content.DialogInterface.BUTTON_POSITIVE));
        assertEquals(activity.getString(R.string.onboarding_notif_settings),
                alert.getButton(android.content.DialogInterface.BUTTON_POSITIVE).getText()
                        .toString());
    }
}
