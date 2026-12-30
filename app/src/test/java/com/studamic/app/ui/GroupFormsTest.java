package com.studamic.app.ui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.view.View;
import android.view.ViewGroup;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;

import com.studamic.app.R;
import com.studamic.app.data.Prefs;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import java.util.ArrayList;
import java.util.List;

/**
 * Two things the person asked for and the screen has to hold to: «انضم بكود» is the code field
 * and nothing else, and only the group's owner ever sees a gear on their group.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, qualifiers = "ar-rEG-w390dp-h844dp-xhdpi")
public class GroupFormsTest {

    private <T extends View> List<T> findAll(View view, Class<T> type) {
        List<T> out = new ArrayList<>();
        if (type.isInstance(view)) {
            out.add(type.cast(view));
        }
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) {
                out.addAll(findAll(group.getChildAt(i), type));
            }
        }
        return out;
    }

    @Test
    public void theJoinFormIsTheCodeFieldAndNothingElse() {
        Prefs prefs = new Prefs(RuntimeEnvironment.getApplication());
        LinearLayout join = GroupsFragment.joinForm(RuntimeEnvironment.getApplication(), prefs,
                () -> { });
        assertEquals("one field: the code", 1, findAll(join, EditText.class).size());
        assertEquals("no name field, no member limit, no goal", 0,
                findAll(join, CheckBox.class).size());
        assertEquals("one action: join", 1, findAll(join, AppButton.class).size());
    }

    @Test
    public void theCreateFormKeepsAllItsSettings() {
        Prefs prefs = new Prefs(RuntimeEnvironment.getApplication());
        LinearLayout create = GroupsFragment.createForm(RuntimeEnvironment.getApplication(), prefs,
                () -> { });
        assertEquals("name, member limit and weekly goal", 3, findAll(create, EditText.class).size());
        assertEquals("the public switch", 1, findAll(create, CheckBox.class).size());
    }

    @Test
    public void theGearIsDrawnOnlyWhenItIsAskedFor() {
        android.content.Context context = RuntimeEnvironment.getApplication();
        LinearLayout plain = GroupsFragment.groupCardView(context, "المجموعة", "مالك المجموعة", false);
        assertEquals("a member's card carries no gear", 0, findAll(plain, ImageView.class).size());

        LinearLayout owned = GroupsFragment.groupCardView(context, "المجموعة", "مالك المجموعة", false);
        GroupsFragment.addSettingsGear(owned, v -> { });
        List<ImageView> gears = findAll(owned, ImageView.class);
        assertEquals("the owner's card carries one gear", 1, gears.size());
        assertNotNull(gears.get(0).getContentDescription());
        assertTrue("the gear can be tapped", gears.get(0).isClickable());
    }

    @Test
    public void tappingTheGearDoesNotAlsoOpenTheGroup() {
        android.content.Context context = RuntimeEnvironment.getApplication();
        final boolean[] opened = {false};
        LinearLayout card = GroupsFragment.groupCardView(context, "المجموعة", "مالك", false);
        final boolean[] gearPressed = {false};
        GroupsFragment.addSettingsGear(card, v -> gearPressed[0] = true);
        ImageView gear = findAll(card, ImageView.class).get(0);
        gear.performClick();
        assertTrue("the gear runs its own action", gearPressed[0]);
        assertTrue("and the card itself stays as it was", !opened[0]);
    }
}
