package com.studamic.app.ui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import android.content.Context;

import androidx.test.core.app.ApplicationProvider;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/** Every way an invitation can fail says its own reason, and shows the raw one underneath. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, qualifiers = "ar-rEG-w390dp-h844dp-xhdpi")
public class InviteFailureTest {

    private Context context() {
        return ApplicationProvider.getApplicationContext();
    }

    private String[] said(String reason) {
        return GroupsFragment.inviteFailureText(context(), new IllegalStateException(reason),
                "يوسف");
    }

    @Test
    public void someoneWhoTurnedInvitationsOffIsNamed() {
        String[] said = said("muted");
        assertTrue(said[0], said[0].contains("قافل استقبال الدعوات"));
        assertTrue("the name is in the message", said[0].contains("يوسف"));
        assertEquals("nothing more to explain", "", said[1]);
    }

    @Test
    public void aRecentOrDailyLimitInvitationSaysToTryLater() {
        assertTrue(said("already-invited")[0].contains("بعتلوا دعوة قريب"));
        assertTrue(said("daily-limit")[0].contains("بعتلوا دعوة قريب"));
    }

    @Test
    public void aLostConnectionSaysSo() {
        assertTrue(said("offline")[0].contains("مفيش اتصال"));
    }

    @Test
    public void aRefusalFromTheRulesSaysItIsNotAllowed() {
        String[] said = said("refused");
        assertTrue(said[0].contains("مش مسموح تبعت دعوة"));
    }

    @Test
    public void anythingElseKeepsItsOwnWordsUnderneath() {
        String[] said = said("something-new-from-the-server");
        assertEquals(context().getString(com.studamic.app.R.string.invite_failed), said[0]);
        assertTrue("the real reason is shown, not hidden: " + said[1],
                said[1].contains("something-new-from-the-server"));
    }

    @Test
    public void aFailureWithNoMessageStillSaysSomething() {
        String[] said = GroupsFragment.inviteFailureText(context(),
                new IllegalStateException(), "يوسف");
        assertTrue("a message is always there", said[0] != null && !said[0].trim().isEmpty());
        assertTrue("and it is not the generic one by accident",
                said[0].equals(context().getString(com.studamic.app.R.string.invite_failed))
                        || said[0].equals(context().getString(
                                com.studamic.app.R.string.groups_needs_signin)));
    }
}
