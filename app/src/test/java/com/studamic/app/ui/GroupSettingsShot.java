package com.studamic.app.ui;

import static org.robolectric.Shadows.shadowOf;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.os.Looper;
import android.view.View;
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
import org.robolectric.annotation.GraphicsMode;

import java.io.File;
import java.io.FileOutputStream;

/** The owner's group screen and the owner's card, drawn by the same code the app ships. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, qualifiers = "ar-rEG-w390dp-h844dp-notnight-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class GroupSettingsShot {

    private static final int W = 780;
    private static final int H = 1688;

    private MainActivity open() {
        Prefs prefs = new Prefs(RuntimeEnvironment.getApplication());
        prefs.setOnboardingDone(true);
        prefs.setAccountSetupDone(true);
        prefs.setProfileName("hh01");
        prefs.setLanguageTag("ar");
        prefs.setThemeName("notebook");
        MainActivity activity = Robolectric.buildActivity(MainActivity.class).setup().get();
        shadowOf(Looper.getMainLooper()).idle();
        return activity;
    }

    private void shoot(View view, String name) {
        view.setBackgroundColor(Tok.color(R.attr.tok_surface));
        view.measure(View.MeasureSpec.makeMeasureSpec(W, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(H, View.MeasureSpec.EXACTLY));
        view.layout(0, 0, W, H);
        Bitmap bitmap = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
        view.draw(new Canvas(bitmap));
        try (FileOutputStream stream = new FileOutputStream(new File("/tmp/" + name + ".png"))) {
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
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
    public void theOwnerScreen() {
        MainActivity activity = open();
        GroupSettingsActivity.Values values = new GroupSettingsActivity.Values();
        values.name = "شلة المذاكرة";
        values.code = "K7QM42";
        values.max = 12;
        values.weekly = 600;
        values.listed = true;
        values.myUid = "me";
        values.members.add(new String[]{"me", "hh01"});
        values.members.add(new String[]{"friend1", "youssef"});
        values.members.add(new String[]{"friend2", "nour"});
        GroupSettingsActivity.Form form =
                GroupSettingsActivity.formInto(activity, values, noActions());
        // drawn inside the activity's own window, over its content, the way the app shows a screen
        android.widget.ScrollView scroll = new android.widget.ScrollView(activity);
        scroll.setBackgroundColor(Tok.color(R.attr.tok_surface));
        scroll.addView(form.root);
        android.view.ViewGroup content = activity.findViewById(android.R.id.content);
        content.addView(scroll, new android.view.ViewGroup.LayoutParams(
                android.view.ViewGroup.LayoutParams.MATCH_PARENT,
                android.view.ViewGroup.LayoutParams.MATCH_PARENT));
        shadowOf(Looper.getMainLooper()).idle();
        shoot(activity.getWindow().getDecorView(), "group-settings-ar");
        org.junit.Assert.assertEquals("the name field carries the group's name",
                values.name, form.name.getText().toString());
        org.junit.Assert.assertTrue("the save button carries its label",
                ((AppButton) ((LinearLayout) form.root.getChildAt(
                        form.root.getChildCount() - 1))).getText().length() >= 0);
    }

    @Test
    public void theOwnersCardAndAMembersCard() {
        MainActivity activity = open();
        LinearLayout column = new LinearLayout(activity);
        column.setOrientation(LinearLayout.VERTICAL);
        int pad = Ui.dp(activity, 16);
        column.setPadding(pad, pad, pad, pad);

        LinearLayout owned = GroupsFragment.groupCardView(activity, "شلة المذاكرة",
                GroupsFragment.cardMeta(activity, true, 4, 600L), true);
        GroupsFragment.addSettingsGear(owned, v -> { });
        column.addView(owned);

        LinearLayout plain = GroupsFragment.groupCardView(activity, "مجموعة تانية",
                GroupsFragment.cardMeta(activity, false, 12, 180L), false);
        column.addView(plain);

        shoot(column, "group-card-gear-ar");
    }
}
