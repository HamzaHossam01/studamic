package com.studamic.app.ui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.content.ClipboardManager;
import android.content.Context;
import android.view.View;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/** «نسخ» beside the join code puts the code on the clipboard and says it did. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, qualifiers = "ar-rEG-w390dp-h844dp-xhdpi")
public class GroupCodeCopyTest {

    private GroupSettingsActivity.Values values() {
        GroupSettingsActivity.Values values = new GroupSettingsActivity.Values();
        values.name = "شلة المذاكرة";
        values.code = "NNR8Y5";
        values.max = 12;
        values.weekly = 600;
        values.myUid = "me";
        values.members.add(new String[]{"me", "حمزة"});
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
    public void theCodeGoesOnTheClipboard() {
        GroupSettingsActivity activity = Robolectric.buildActivity(
                GroupSettingsActivity.class).setup().get();
        GroupSettingsActivity.Form form = GroupSettingsActivity.formInto(activity, values(),
                noActions());
        View copy = form.root.findViewWithTag("group_code_copy");
        assertNotNull("the copy button is on the screen", copy);
        assertEquals("the code itself is still shown big", "NNR8Y5",
                form.codeValue.getText().toString());

        copy.performClick();

        ClipboardManager clipboard = (ClipboardManager) activity.getSystemService(
                Context.CLIPBOARD_SERVICE);
        assertNotNull(clipboard.getPrimaryClip());
        assertEquals("NNR8Y5",
                clipboard.getPrimaryClip().getItemAt(0).coerceToText(activity).toString());
    }

    @Test
    public void theButtonSaysItCopiedAndGoesBack() {
        GroupSettingsActivity activity = Robolectric.buildActivity(
                GroupSettingsActivity.class).setup().get();
        GroupSettingsActivity.Form form = GroupSettingsActivity.formInto(activity, values(),
                noActions());
        // on screen, the way the app shows it, so the timed label change really runs
        android.view.ViewGroup content = activity.findViewById(android.R.id.content);
        content.addView(form.root, new android.view.ViewGroup.LayoutParams(
                android.view.ViewGroup.LayoutParams.MATCH_PARENT,
                android.view.ViewGroup.LayoutParams.MATCH_PARENT));
        AppButton copy = (AppButton) form.root.findViewWithTag("group_code_copy");
        copy.performClick();
        assertEquals(activity.getString(com.studamic.app.R.string.groups_settings_copied),
                copy.getText().toString());
        org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper())
                .idleFor(java.time.Duration.ofSeconds(3));
        assertEquals(activity.getString(com.studamic.app.R.string.groups_settings_copy),
                copy.getText().toString());
    }

    @Test
    public void copyingIsNotTheSameButtonAsANewCode() {
        GroupSettingsActivity activity = Robolectric.buildActivity(
                GroupSettingsActivity.class).setup().get();
        GroupSettingsActivity.Form form = GroupSettingsActivity.formInto(activity, values(),
                noActions());
        AppButton copy = (AppButton) form.root.findViewWithTag("group_code_copy");
        assertTrue("the copy button says نسخ",
                copy.getText().toString().equals(
                        activity.getString(com.studamic.app.R.string.groups_settings_copy)));
        assertTrue("and the new-code button says something else",
                !copy.getText().toString().equals(
                        activity.getString(com.studamic.app.R.string.groups_settings_new_code)));
    }
}
