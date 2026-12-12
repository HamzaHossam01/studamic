package com.studamic.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import static org.robolectric.Shadows.shadowOf;

import android.app.Activity;
import android.app.Dialog;
import android.os.Looper;
import android.view.View;

import androidx.fragment.app.Fragment;

import com.studamic.app.ui.TabBar;
import com.studamic.app.data.Db;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowDialog;

import java.time.LocalDate;

/** The rest of the clickable surface: planner rows, subject rows, exams, cards, export. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class MoreControlsTest {

    private void idle() {
        shadowOf(Looper.getMainLooper()).idle();
    }

    private View click(View v) {
        assertNotNull(v);
        v.performClick();
        idle();
        return v;
    }

    @Test
    public void homeAddSubjectOpensTheSubjectsTab() {
        MainActivity activity = Robolectric.buildActivity(MainActivity.class).setup().get();
        idle();
        click(activity.findViewById(R.id.add_subject_plus));
        TabBar nav = activity.findViewById(R.id.bottom_nav);
        assertEquals("add subject must switch to the subjects tab", R.id.nav_subjects,
                nav.getSelectedItemId());
    }

    @Test
    public void plannerCheckboxAndMoveFinishTheTask() {
        MainActivity activity = Robolectric.buildActivity(MainActivity.class).setup().get();
        idle();
        Db db = Db.get(activity);
        String today = LocalDate.now().toString();
        String yesterday = LocalDate.now().minusDays(1).toString();
        db.addTask(today, "Read chapter 3");
        db.addTask(yesterday, "Old task");
        TabBar nav = activity.findViewById(R.id.bottom_nav);
        nav.setSelectedItemId(R.id.nav_planner);
        idle();
        String tomorrow = LocalDate.now().plusDays(1).toString();
        click(activity.findViewById(R.id.move_unfinished));
        boolean moved = false;
        for (Db.TaskItem task : db.tasks(tomorrow)) {
            if ("Read chapter 3".equals(task.title)) {
                moved = true;
            }
        }
        assertTrue("move unfinished must push today's open task to tomorrow", moved);
    }

    @Test
    public void subjectsRowOpensTheEditor() {
        MainActivity activity = Robolectric.buildActivity(MainActivity.class).setup().get();
        Db.get(activity).addSubject("Math", 0xFF1E6BFF);
        TabBar nav = activity.findViewById(R.id.bottom_nav);
        nav.setSelectedItemId(R.id.nav_subjects);
        idle();
        ShadowDialog.reset();
        androidx.recyclerview.widget.RecyclerView list =
                activity.findViewById(R.id.subject_list);
        assertNotNull(list);
        assertTrue("the subject list must have a row", list.getChildCount() > 0);
        click(list.getChildAt(0));
        assertNotNull("a subject row must open the editor", ShadowDialog.getLatestDialog());
    }

    @Test
    public void examsAddButtonOpensADialog() {
        com.studamic.app.ui.ExamsActivity exams =
                Robolectric.buildActivity(com.studamic.app.ui.ExamsActivity.class).setup().get();
        idle();
        ShadowDialog.reset();
        View add = firstButton(exams.findViewById(android.R.id.content));
        assertNotNull("the exams screen must have an add button", add);
        click(add);
        assertNotNull("add exam must open a dialog", ShadowDialog.getLatestDialog());
    }

    private View firstButton(View root) {
        if (root instanceof android.widget.Button) {
            return root;
        }
        if (root instanceof android.view.ViewGroup) {
            android.view.ViewGroup group = (android.view.ViewGroup) root;
            for (int i = 0; i < group.getChildCount(); i++) {
                View found = firstButton(group.getChildAt(i));
                if (found != null) {
                    return found;
                }
            }
        }
        return null;
    }

    @Test
    public void flashcardsAddButtonOpensADialog() {
        com.studamic.app.ui.FlashcardsActivity cards =
                Robolectric.buildActivity(com.studamic.app.ui.FlashcardsActivity.class).setup().get();
        idle();
        ShadowDialog.reset();
        click(cards.findViewById(R.id.cards_add));
        assertNotNull("add card must open a dialog", ShadowDialog.getLatestDialog());
    }

    @Test
    public void settingsExportAsksForADestination() {
        SettingsActivity settings = Robolectric.buildActivity(SettingsActivity.class).setup().get();
        idle();
        click(settings.findViewById(R.id.export_csv));
        assertNotNull("export must ask for a file",
                shadowOf((Activity) settings).getNextStartedActivityForResult());
    }

    @Test
    public void onboardingSkipLeavesTheFlow() {
        com.studamic.app.ui.OnboardingActivity onboarding = Robolectric.buildActivity(
                com.studamic.app.ui.OnboardingActivity.class).setup().get();
        idle();
        click(onboarding.findViewById(R.id.onboarding_skip));
        assertTrue("skip must finish onboarding", onboarding.isFinishing());
    }
}
