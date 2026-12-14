package com.studamic.app;

import static org.robolectric.Shadows.shadowOf;

import android.app.Dialog;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.os.Looper;
import android.view.View;
import android.widget.LinearLayout;

import com.studamic.app.cloud.Cloud;
import com.studamic.app.data.Prefs;
import com.studamic.app.ui.GroupsFragment;
import com.studamic.app.ui.ProfileSheet;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.shadows.ShadowDialog;

import java.io.File;
import java.io.FileOutputStream;

/** The profile sheet with the account-bound name, the invitation dialog and a ranking line. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, qualifiers = "ar-w390dp-h844dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class NameShots {

    private void save(View decor, String name, int width) {
        decor.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.AT_MOST),
                View.MeasureSpec.makeMeasureSpec(2532, View.MeasureSpec.AT_MOST));
        int w = Math.max(1, decor.getMeasuredWidth());
        int h = Math.max(1, decor.getMeasuredHeight());
        decor.layout(0, 0, w, h);
        Bitmap bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        decor.draw(new Canvas(bitmap));
        try (FileOutputStream stream = new FileOutputStream(new File("/tmp/" + name + ".png"))) {
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
        System.out.println("PROBE " + name + " " + w + "x" + h);
    }

    private void profile(String name) {
        MainActivity activity = Robolectric.buildActivity(MainActivity.class).setup().get();
        new Prefs(activity).setProfileName("حمزة");
        shadowOf(Looper.getMainLooper()).idle();
        ProfileSheet.show(activity);
        shadowOf(Looper.getMainLooper()).idle();
        Dialog dialog = ShadowDialog.getLatestDialog();
        save(dialog.getWindow().getDecorView(), name, 1170);
    }

    @Test
    public void profileSheetArabic() {
        profile("name-profile-ar");
    }

    @Test
    @Config(sdk = 34, qualifiers = "en-w390dp-h844dp-xxhdpi")
    public void profileSheetEnglish() {
        new Prefs(androidx.test.core.app.ApplicationProvider.getApplicationContext())
                .setLanguageTag("en");
        profile("name-profile-en");
    }

    @Test
    public void inviteDialog() {
        MainActivity activity = Robolectric.buildActivity(MainActivity.class).setup().get();
        GroupsFragment.inviteDialog(activity, "gid", "شلة المذاكرة", null).show();
        shadowOf(Looper.getMainLooper()).idle();
        save(ShadowDialog.getLatestDialog().getWindow().getDecorView(), "invite-dialog-ar", 1170);
    }

    @Test
    public void rankingLine() {
        MainActivity activity = Robolectric.buildActivity(MainActivity.class).setup().get();
        LinearLayout column = new LinearLayout(activity);
        column.setOrientation(LinearLayout.VERTICAL);
        column.setBackgroundColor(activity.getColor(R.color.bg));
        int pad = Math.round(16 * activity.getResources().getDisplayMetrics().density);
        column.setPadding(pad, pad, pad, pad);

        Cloud.RankRow one = new Cloud.RankRow();
        one.name = "حمزة";
        one.minutes = 185;
        one.goalPercent = 31;
        one.isOwner = true;
        column.addView(GroupsFragment.rankRow(activity, one, 1, true));

        Cloud.RankRow two = new Cloud.RankRow();
        two.name = "مريم";
        two.minutes = 120;
        two.goalPercent = 20;
        column.addView(GroupsFragment.rankRow(activity, two, 2, false));

        save(column, "name-rank-row", 1170);
    }
}
