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
import com.studamic.app.ui.Fmt;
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
    public void theCardSaysHowManyAreInTheGroupNow() {
        String four = GroupsFragment.cardMeta(context(), true, 4, 600L);
        assertTrue("the owner badge is on his own group", four.contains("مالك"));
        assertTrue("the real count is on the card", four.contains(Fmt.num(4)));
        assertTrue("and his hours", four.contains(Fmt.durationWords(600)));
        String twelve = GroupsFragment.cardMeta(context(), false, 12, 0L);
        assertTrue("the count follows the members", twelve.contains(Fmt.num(12)));
        assertTrue("a member's card says so", twelve.contains("عضو"));
        assertTrue("a count that changed shows the new one",
                GroupsFragment.cardMeta(context(), false, 3, 0L).contains(Fmt.num(3)));
    }

    @Test
    public void theCardNeverSaysNobodyIsInIt() {
        // Not read yet, or the group document carries no count: he is still in it himself.
        String unknown = GroupsFragment.cardMeta(context(), true, -1, 0L);
        assertTrue("at least him", unknown.contains(Fmt.num(1)));
        assertTrue("never zero", !unknown.contains(Fmt.num(0) + " "));
        assertTrue(GroupsFragment.cardMeta(context(), true, 0, 0L).contains(Fmt.num(1)));
    }

    @Test
    public void theLastCountSeenIsKeptForTheNextCard() {
        Prefs prefs = new Prefs(context());
        assertEquals("nothing known yet", -1, prefs.memberCount("gid-count"));
        prefs.setMemberCount("gid-count", 4);
        assertEquals(4, prefs.memberCount("gid-count"));
        prefs.setMemberCount("gid-count", 3);
        assertEquals("it follows the members", 3, prefs.memberCount("gid-count"));
        prefs.setMemberCount("gid-count", -1);
        assertEquals("a bad number never lands", 3, prefs.memberCount("gid-count"));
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
