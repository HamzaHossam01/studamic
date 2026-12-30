package com.studamic.app.ui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import android.view.View;
import android.view.ViewGroup;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.TextView;

import com.studamic.app.R;
import com.studamic.app.data.Prefs;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import java.util.ArrayList;
import java.util.List;

/**
 * The owner's screen has to carry every setting the create form asks for, in the same order, plus
 * the join code, the members, the ownership and the end of the group.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, qualifiers = "ar-rEG-w390dp-h844dp-xhdpi")
public class GroupSettingsFormTest {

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

    private GroupSettingsActivity.Values values() {
        GroupSettingsActivity.Values values = new GroupSettingsActivity.Values();
        values.name = "شلة المذاكرة";
        values.code = "K7QM42";
        values.max = 12;
        values.weekly = 600;
        values.listed = true;
        values.myUid = "me";
        values.members.add(new String[]{"me", "hh01"});
        values.members.add(new String[]{"friend1", "youssef"});
        return values;
    }

    private GroupSettingsActivity.Actions noActions() {
        return new GroupSettingsActivity.Actions() {
            public void save(String name, String max, String goal, boolean listed) {
            }

            public void newCode() {
            }

            public void remove(String[] member) {
            }

            public void transfer(String[] member) {
            }

            public void delete() {
            }
        };
    }

    @Test
    public void everySettingFromTheCreateFormIsOnTheScreen() {
        Prefs prefs = new Prefs(RuntimeEnvironment.getApplication());
        prefs.setOnboardingDone(true);
        com.studamic.app.MainActivity activity =
                Robolectric.buildActivity(com.studamic.app.MainActivity.class).setup().get();
        GroupSettingsActivity.Form form =
                GroupSettingsActivity.formInto(activity, values(), noActions());

        List<EditText> fields = findAll(form.root, EditText.class);
        assertEquals("name, member limit and weekly goal", 3, fields.size());
        assertEquals("the name is filled in", "شلة المذاكرة", fields.get(0).getText().toString());
        assertEquals("the limit is filled in", "12", fields.get(1).getText().toString());
        assertEquals("the goal is filled in", "10:00", fields.get(2).getText().toString());
        assertEquals("the public switch keeps its state", 1,
                findAll(form.root, CheckBox.class).size());
        assertTrue("it is on, as the group is listed", findAll(form.root, CheckBox.class)
                .get(0).isChecked());
        assertEquals("the join code is shown", "K7QM42", form.codeValue.getText().toString());
    }

    @Test
    public void theOwnerIsNotOfferedRemovalFromTheirOwnGroup() {
        Prefs prefs = new Prefs(RuntimeEnvironment.getApplication());
        prefs.setOnboardingDone(true);
        com.studamic.app.MainActivity activity =
                Robolectric.buildActivity(com.studamic.app.MainActivity.class).setup().get();
        GroupSettingsActivity.Form form =
                GroupSettingsActivity.formInto(activity, values(), noActions());
        int removeLinks = 0;
        for (TextView text : findAll(form.membersBox, TextView.class)) {
            if (activity.getString(R.string.groups_settings_remove).contentEquals(text.getText())) {
                removeLinks++;
            }
        }
        assertEquals("one row per other member, and none for the owner", 1, removeLinks);
        assertEquals("the owner's row says who it is", 1, findAll(form.membersBox, TextView.class)
                .stream().filter(t -> t.getText().toString().contains("hh01")).count());
    }

    @Test
    public void theEndOfTheGroupIsBehindAConfirmation() {
        Prefs prefs = new Prefs(RuntimeEnvironment.getApplication());
        prefs.setOnboardingDone(true);
        com.studamic.app.MainActivity activity =
                Robolectric.buildActivity(com.studamic.app.MainActivity.class).setup().get();
        final boolean[] asked = {false};
        GroupSettingsActivity.Actions actions = new GroupSettingsActivity.Actions() {
            public void save(String name, String max, String goal, boolean listed) {
            }

            public void newCode() {
            }

            public void remove(String[] member) {
            }

            public void transfer(String[] member) {
            }

            public void delete() {
                asked[0] = true;
            }
        };
        GroupSettingsActivity.Form form =
                GroupSettingsActivity.formInto(activity, values(), actions);
        View last = form.root.getChildAt(form.root.getChildCount() - 1);
        last.performClick();
        assertTrue("the delete button asks before anything happens", asked[0]);
    }
}
