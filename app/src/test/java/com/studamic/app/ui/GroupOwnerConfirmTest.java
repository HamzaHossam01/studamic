package com.studamic.app.ui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import static org.robolectric.Shadows.shadowOf;

import android.app.Dialog;
import android.content.DialogInterface;
import android.os.Looper;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.appcompat.app.AlertDialog;

import com.studamic.app.R;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowDialog;

import java.util.ArrayList;
import java.util.List;

/**
 * «شيل» and «نقل» on one line beside the member, in the settings screen and in the member's
 * profile, and neither of them does anything until the question is answered with a yes.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, qualifiers = "ar-rEG-w390dp-h844dp-xhdpi")
public class GroupOwnerConfirmTest {

    private static final String FRIEND = "يوسف";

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

    private List<TextView> textsWith(View root, String text) {
        List<TextView> out = new ArrayList<>();
        for (TextView view : findAll(root, TextView.class)) {
            if (view.getText() != null && view.getText().toString().equals(text)) {
                out.add(view);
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
        values.myUid = "me";
        values.members.add(new String[]{"me", "حمزة"});
        values.members.add(new String[]{"friend1", FRIEND});
        return values;
    }

    private static class Recorder implements GroupSettingsActivity.Actions {
        final List<String> done = new ArrayList<>();

        public void save(String name, String max, String goal, boolean listed) {
            done.add("save");
        }

        public void newCode() {
            done.add("newCode");
        }

        public void remove(String[] member) {
            done.add("remove:" + member[1]);
        }

        public void transfer(String[] member) {
            done.add("transfer:" + member[1]);
        }

        public void delete() {
            done.add("delete");
        }
    }

    /** Every piece of text inside a dialog, title and body alike. */
    private static String dialogText(AlertDialog dialog) {
        StringBuilder out = new StringBuilder();
        List<TextView> views = new ArrayList<>();
        if (dialog.getWindow() != null) {
            collect(dialog.getWindow().getDecorView(), views);
        }
        for (TextView view : views) {
            if (view.getText() != null) {
                out.append(view.getText()).append('\n');
            }
        }
        return out.toString();
    }

    private static void collect(View view, List<TextView> out) {
        if (view instanceof TextView) {
            out.add((TextView) view);
        }
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) {
                collect(group.getChildAt(i), out);
            }
        }
    }

    /** The view that actually answers a tap: a label inside a button hands it to the button. */
    private static View tapTarget(View view) {
        View current = view;
        while (current != null) {
            if (current.hasOnClickListeners()) {
                return current;
            }
            current = current.getParent() instanceof View ? (View) current.getParent() : null;
        }
        return view;
    }

    private void yes(AlertDialog dialog) {
        dialog.getButton(DialogInterface.BUTTON_POSITIVE).performClick();
        shadowOf(Looper.getMainLooper()).idle();
    }

    private AlertDialog latest() {
        Dialog dialog = ShadowDialog.getLatestDialog();
        assertNotNull("a question was asked", dialog);
        assertTrue("the question is on screen", dialog.isShowing());
        return (AlertDialog) dialog;
    }

    // ---------------------------------------------------------------- the settings screen

    @Test
    public void bothActionsSitBesideTheMemberAndTheOldSectionIsGone() {
        GroupSettingsActivity activity = Robolectric.buildActivity(
                GroupSettingsActivity.class).setup().get();
        GroupSettingsActivity.Form form = GroupSettingsActivity.formInto(activity, values(),
                new Recorder());
        assertEquals("«شيل» on the member's own line", 1, textsWith(form.membersBox,
                activity.getString(R.string.groups_settings_remove)).size());
        assertEquals("«نقل الملكية» on the same line, in full", 1, textsWith(form.membersBox,
                activity.getString(R.string.groups_settings_transfer_short)).size());
        assertEquals("and no second copy of it anywhere on the screen", 1, textsWith(form.root,
                activity.getString(R.string.groups_settings_transfer)).size());
        // The two links share the member's row, so they have one parent between them.
        View remove = textsWith(form.membersBox,
                activity.getString(R.string.groups_settings_remove)).get(0);
        View transfer = textsWith(form.membersBox,
                activity.getString(R.string.groups_settings_transfer_short)).get(0);
        assertTrue("both on one line", remove.getParent() == transfer.getParent());
    }

    @Test
    public void hisOwnRowCarriesNeitherAction() {
        GroupSettingsActivity activity = Robolectric.buildActivity(
                GroupSettingsActivity.class).setup().get();
        GroupSettingsActivity.Form form = GroupSettingsActivity.formInto(activity, values(),
                new Recorder());
        View own = null;
        for (TextView view : findAll(form.membersBox, TextView.class)) {
            if (view.getText() != null && view.getText().toString().startsWith("أنت")) {
                own = (View) view.getParent();
            }
        }
        assertNotNull("his own line is there", own);
        assertEquals("no action on his own line", 0,
                textsWith(own, activity.getString(R.string.groups_settings_remove)).size());
        assertEquals("and no transfer either", 0,
                textsWith(own, activity.getString(R.string.groups_settings_transfer_short)).size());
    }

    @Test
    public void removeAsksBeforeItRemoves() {
        GroupSettingsActivity activity = Robolectric.buildActivity(
                GroupSettingsActivity.class).setup().get();
        final List<String> ran = new ArrayList<>();
        GroupOwnerActions.confirmRemove(activity, FRIEND, () -> ran.add("removed"));
        assertTrue("nothing happened yet", ran.isEmpty());
        yes(latest());
        assertEquals(1, ran.size());
    }

    @Test
    public void sayingNoRemovesNobody() {
        GroupSettingsActivity activity = Robolectric.buildActivity(
                GroupSettingsActivity.class).setup().get();
        final List<String> ran = new ArrayList<>();
        AlertDialog dialog = GroupOwnerActions.confirmRemove(activity, FRIEND,
                () -> ran.add("removed"));
        dialog.getButton(DialogInterface.BUTTON_NEGATIVE).performClick();
        shadowOf(Looper.getMainLooper()).idle();
        assertTrue("the member stays", ran.isEmpty());
    }

    @Test
    public void transferAsksBeforeItHandsTheGroupOver() {
        GroupSettingsActivity activity = Robolectric.buildActivity(
                GroupSettingsActivity.class).setup().get();
        final List<String> ran = new ArrayList<>();
        AlertDialog dialog = GroupOwnerActions.confirmTransfer(activity, FRIEND,
                () -> ran.add("transferred"));
        assertTrue(dialogText(dialog).contains(FRIEND));
        assertTrue("nothing happened yet", ran.isEmpty());
        yes(dialog);
        assertEquals(1, ran.size());
    }

    @Test
    public void aNewCodeIsAskedAboutFirst() {
        GroupSettingsActivity activity = Robolectric.buildActivity(
                GroupSettingsActivity.class).setup().get();
        final List<String> ran = new ArrayList<>();
        AlertDialog dialog = GroupOwnerActions.confirmNewCode(activity, () -> ran.add("new"));
        assertTrue("nothing happened yet", ran.isEmpty());
        dialog.getButton(DialogInterface.BUTTON_NEGATIVE).performClick();
        shadowOf(Looper.getMainLooper()).idle();
        assertTrue("the old code still works", ran.isEmpty());
        yes(GroupOwnerActions.confirmNewCode(activity, () -> ran.add("new")));
        assertEquals(1, ran.size());
    }

    @Test
    public void deletingTheGroupIsAskedAboutFirst() {
        GroupSettingsActivity activity = Robolectric.buildActivity(
                GroupSettingsActivity.class).setup().get();
        final List<String> ran = new ArrayList<>();
        AlertDialog dialog = GroupOwnerActions.confirmDelete(activity, "شلة المذاكرة",
                () -> ran.add("deleted"));
        assertTrue(dialogText(dialog).contains("شلة المذاكرة"));
        assertTrue("nothing happened yet", ran.isEmpty());
        yes(dialog);
        assertEquals(1, ran.size());
    }

    @Test
    public void theRowButtonsAskThroughTheScreensOwnQuestions() {
        GroupSettingsActivity activity = Robolectric.buildActivity(
                GroupSettingsActivity.class).setup().get();
        final List<String> ran = new ArrayList<>();
        GroupSettingsActivity.Actions actions = new GroupSettingsActivity.Actions() {
            public void save(String name, String max, String goal, boolean listed) {
            }

            public void newCode() {
            }

            public void remove(String[] member) {
                GroupOwnerActions.confirmRemove(activity, member[1],
                        () -> ran.add("remove:" + member[1]));
            }

            public void transfer(String[] member) {
                GroupOwnerActions.confirmTransfer(activity, member[1],
                        () -> ran.add("transfer:" + member[1]));
            }

            public void delete() {
            }
        };
        GroupSettingsActivity.Form form = GroupSettingsActivity.formInto(activity, values(),
                actions);
        tapTarget(textsWith(form.root,
                activity.getString(R.string.groups_settings_remove)).get(0)).performClick();
        assertTrue("the question comes first", ran.isEmpty());
        yes(latest());
        assertEquals("remove:" + FRIEND, ran.get(0));

        tapTarget(textsWith(form.root,
                activity.getString(R.string.groups_settings_transfer_short)).get(0)).performClick();
        assertEquals("still just the removal", 1, ran.size());
        yes(latest());
        assertEquals("transfer:" + FRIEND, ran.get(1));
    }

    // ---------------------------------------------------------------- the member's profile

    private MemberSheet.Member member() {
        MemberSheet.Member member = new MemberSheet.Member();
        member.uid = "friend1";
        member.name = FRIEND;
        member.handle = "youssef";
        return member;
    }

    private static class OwnerRecorder implements MemberSheet.OwnerActions {
        final List<String> done = new ArrayList<>();

        public void remove() {
            done.add("remove");
        }

        public void transfer() {
            done.add("transfer");
        }
    }

    @Test
    public void theProfileCarriesBothActionsForTheOwner() {
        GroupSettingsActivity activity = Robolectric.buildActivity(
                GroupSettingsActivity.class).setup().get();
        View sheet = MemberSheet.build(activity, member(), v -> { }, new OwnerRecorder());
        assertEquals("«شيل» on the profile", 1, textsWith(sheet,
                activity.getString(R.string.groups_settings_remove)).size());
        assertEquals("«نقل الملكية» on the profile", 1, textsWith(sheet,
                activity.getString(R.string.groups_settings_transfer)).size());
    }

    @Test
    public void aMemberNeverSeesThoseActionsOnAProfile() {
        GroupSettingsActivity activity = Robolectric.buildActivity(
                GroupSettingsActivity.class).setup().get();
        View sheet = MemberSheet.build(activity, member(), v -> { }, null);
        assertEquals(0, textsWith(sheet,
                activity.getString(R.string.groups_settings_remove)).size());
        assertEquals(0, textsWith(sheet,
                activity.getString(R.string.groups_settings_transfer)).size());
    }

    @Test
    public void theProfileAsksBeforeItRemoves() {
        GroupSettingsActivity activity = Robolectric.buildActivity(
                GroupSettingsActivity.class).setup().get();
        OwnerRecorder owner = new OwnerRecorder();
        View sheet = MemberSheet.build(activity, member(), v -> { }, owner);
        tapTarget(textsWith(sheet,
                activity.getString(R.string.groups_settings_remove)).get(0)).performClick();
        assertTrue("the question comes first", owner.done.isEmpty());
        yes(latest());
        assertEquals("remove", owner.done.get(0));
    }

    @Test
    public void theProfileAsksBeforeItTransfers() {
        GroupSettingsActivity activity = Robolectric.buildActivity(
                GroupSettingsActivity.class).setup().get();
        OwnerRecorder owner = new OwnerRecorder();
        View sheet = MemberSheet.build(activity, member(), v -> { }, owner);
        tapTarget(textsWith(sheet,
                activity.getString(R.string.groups_settings_transfer)).get(0)).performClick();
        assertTrue("the question comes first", owner.done.isEmpty());
        yes(latest());
        assertEquals("transfer", owner.done.get(0));
    }

    @Test
    public void hisOwnProfileCarriesNoOwnerActions() {
        GroupSettingsActivity activity = Robolectric.buildActivity(
                GroupSettingsActivity.class).setup().get();
        MemberSheet.Member self = member();
        self.self = true;
        View sheet = MemberSheet.build(activity, self, v -> { }, new OwnerRecorder());
        assertFalse("no removal of himself",
                textsWith(sheet, activity.getString(R.string.groups_settings_remove)).size() > 0);
    }
}
