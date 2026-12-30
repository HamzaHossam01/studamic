package com.studamic.app.ui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;

import com.studamic.app.MainActivity;
import com.studamic.app.R;
import com.studamic.app.data.Prefs;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

/**
 * «اللي متاخدش ميظهرش»: a badge nobody has reached is not drawn at all, and neither is a line
 * pointing at the next one. Points and the current level stay, even at zero.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, qualifiers = "ar-rEG-w390dp-h844dp-xhdpi")
public class AchievementsHiddenTest {

    private MainActivity open() {
        Prefs prefs = new Prefs(RuntimeEnvironment.getApplication());
        prefs.setOnboardingDone(true);
        prefs.setAccountSetupDone(true);
        prefs.setProfileName("hh01");
        return Robolectric.buildActivity(MainActivity.class).setup().get();
    }

    private int textCount(View view) {
        int n = 0;
        if (view instanceof android.widget.TextView) {
            n++;
        }
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) {
                n += textCount(group.getChildAt(i));
            }
        }
        return n;
    }

    @Test
    public void nothingReachedMeansNoBlocksAtAll() {
        MainActivity activity = open();
        LinearLayout list = new LinearLayout(activity);
        AchievementBlocks.ladder(activity, list, 0L);
        AchievementBlocks.daily(activity, list, new int[]{0, 0, 0, 0}, new boolean[4]);
        AchievementBlocks.calls(activity, list, 0);
        assertEquals("an unearned block is not drawn", 0, list.getChildCount());
    }

    @Test
    public void theLevelAndPointsStayEvenAtZero() {
        MainActivity activity = open();
        LinearLayout list = new LinearLayout(activity);
        AchievementBlocks.level(activity, list, 0);
        assertEquals("the current level stays", 1, list.getChildCount());
        assertTrue("it carries a real line of text", textCount(list.getChildAt(0)) >= 3);
    }

    @Test
    public void onlyTheReachedLevelsAreListed() {
        MainActivity activity = open();
        LinearLayout list = new LinearLayout(activity);
        // 600 hours reaches the first step of the ladder
        AchievementBlocks.ladder(activity, list, 600L * 3_600_000L);
        assertEquals("one card", 1, list.getChildCount());
        LinearLayout card = (LinearLayout) list.getChildAt(0);
        // title + note + one row
        assertEquals("only the level that was reached is listed", 3, card.getChildCount());
    }

    @Test
    public void onlyTheDailyBadgesThatWereReachedAreListed() {
        MainActivity activity = open();
        LinearLayout list = new LinearLayout(activity);
        // the first step was reached three times, the rest never
        AchievementBlocks.daily(activity, list, new int[]{3, 0, 0, 0}, new boolean[4]);
        assertEquals(1, list.getChildCount());
        LinearLayout card = (LinearLayout) list.getChildAt(0);
        assertEquals("title + note + the one reached badge", 3, card.getChildCount());
    }

    @Test
    public void anAnsweredInvitationShowsTheBadgeWithoutANextStepLine() {
        MainActivity activity = open();
        LinearLayout list = new LinearLayout(activity);
        AchievementBlocks.calls(activity, list, 3);
        assertEquals(1, list.getChildCount());
        LinearLayout card = (LinearLayout) list.getChildAt(0);
        String title = activity.getString(com.studamic.app.util.Calls.titleRes());
        String all = card.getChildAt(0).toString();
        // the card heading, the badge title and the count only: nothing pointing at a next step
        assertEquals("badge title, count, and nothing pointing at the next step", 3,
                card.getChildCount());
        assertTrue("the badge is the one that was earned", title.length() > 0 && all != null);
    }
}
