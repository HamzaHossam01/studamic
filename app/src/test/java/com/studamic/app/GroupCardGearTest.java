package com.studamic.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.test.core.app.ApplicationProvider;

import com.studamic.app.data.Prefs;
import com.studamic.app.ui.GroupsFragment;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/**
 * The owner's gear on a group card: on his own groups from the first frame, never on someone
 * else's, only ever one, and the card still reads by its parts the way the screen reads it.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, qualifiers = "ar-w390dp-h844dp-xxhdpi")
public class GroupCardGearTest {

    private static final String OWNED = "ساعة تركيز";

    private Context context() {
        return ApplicationProvider.getApplicationContext();
    }

    private static View gear(LinearLayout card) {
        return card.findViewWithTag("group_settings_gear");
    }

    @Test
    public void ownerCardCarriesOneGearBesideTheName() {
        LinearLayout card = GroupsFragment.groupCardFor(context(), OWNED, "مالك المجموعة · ٤ أعضاء",
                true, true, v -> { });
        LinearLayout head = (LinearLayout) card.findViewWithTag("group_card_header");
        assertNotNull("the card has a header row", head);
        assertEquals("the name and the gear", 2, head.getChildCount());
        assertEquals(OWNED, ((TextView) head.getChildAt(0)).getText().toString());
        assertNotNull("the owner's card carries the gear", gear(card));
        assertEquals("the gear sits after the name", 1, head.indexOfChild(gear(card)));
        assertTrue("the gear is reachable for a screen reader",
                gear(card).getContentDescription() != null
                        && gear(card).getContentDescription().length() > 0);
    }

    @Test
    public void memberCardCarriesNoGear() {
        LinearLayout card = GroupsFragment.groupCardFor(context(), "ثانوية عامة",
                "عضو · ١٢ عضو", false, false, v -> { });
        assertNull("a member sees no settings control", gear(card));
        LinearLayout head = (LinearLayout) card.findViewWithTag("group_card_header");
        assertEquals("only the name in the header", 1, head.getChildCount());
    }

    @Test
    public void theGearIsAddedOnce() {
        LinearLayout card = GroupsFragment.groupCardView(context(), OWNED, "مالك المجموعة", true);
        GroupsFragment.addSettingsGear(card, v -> { });
        GroupsFragment.addSettingsGear(card, v -> { });
        LinearLayout head = (LinearLayout) card.findViewWithTag("group_card_header");
        assertEquals(2, head.getChildCount());
    }

    @Test
    public void theCardStillReadsByNameAndMeta() {
        LinearLayout card = GroupsFragment.groupCardFor(context(), OWNED, "مالك المجموعة · ٤ أعضاء",
                true, true, v -> { });
        // What the screen does after the card is built: the header's first child is the name and
        // the card's second child is the line under it.
        LinearLayout head = (LinearLayout) card.findViewWithTag("group_card_header");
        TextView name = (TextView) head.getChildAt(0);
        TextView meta = (TextView) card.getChildAt(1);
        assertEquals(OWNED, name.getText().toString());
        assertTrue(meta.getText().toString().contains("٤"));
    }

    @Test
    public void theGearOpensTheSettings() {
        final boolean[] opened = {false};
        LinearLayout card = GroupsFragment.groupCardFor(context(), OWNED, "مالك المجموعة",
                false, true, v -> opened[0] = true);
        gear(card).performClick();
        assertTrue("the gear opens the group settings", opened[0]);
    }

    @Test
    public void ownershipIsRememberedSoTheGearDoesNotWaitOnTheRead() {
        Prefs prefs = new Prefs(context());
        prefs.setOwnsGroup("gid-owned", true);
        prefs.setOwnsGroup("gid-member", false);
        assertTrue(prefs.ownsGroup("gid-owned"));
        assertTrue("a group never seen is not his", !prefs.ownsGroup("gid-member"));
        assertTrue("an unknown group is not his", !prefs.ownsGroup("gid-unknown"));
    }
}
