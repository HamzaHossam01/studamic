package com.studamic.app;

import static org.robolectric.Shadows.shadowOf;

import android.app.Dialog;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.os.Looper;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.studamic.app.data.Prefs;
import com.studamic.app.ui.GroupsFragment;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.shadows.ShadowDialog;

import java.io.File;
import java.io.FileOutputStream;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, qualifiers = "ar-w390dp-h844dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class QaShots {

    private static final int W = 1170;
    private static final int H = 2532;

    private void shoot(View view, String name, int height) {
        view.measure(View.MeasureSpec.makeMeasureSpec(W, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY));
        view.layout(0, 0, W, height);
        Bitmap bitmap = Bitmap.createBitmap(W, height, Bitmap.Config.ARGB_8888);
        view.draw(new Canvas(bitmap));
        try (FileOutputStream out = new FileOutputStream(new File("/tmp/qa-" + name + ".png"))) {
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    private FrameLayout frame(MainActivity a, View content, int height) {
        FrameLayout holder = new FrameLayout(a);
        holder.setBackgroundColor(a.getColor(R.color.bg));
        holder.addView(content, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return holder;
    }

    @Test
    public void switcher() {
        MainActivity a = Robolectric.buildActivity(MainActivity.class).setup().get();
        Prefs prefs = new Prefs(a);
        prefs.rememberGroup("g1", "شلة الرياضيات");
        prefs.rememberGroup("g2", "Physics crew");
        prefs.rememberGroup("g3", "3rd prep");
        View v = GroupsFragment.switcherView(a, prefs, "g2", id -> { }, () -> { });
        shoot(frame(a, v, 240), "switcher-ar", 240);
    }

    @Test
    public void settingsStudentType() {
        MainActivity a = Robolectric.buildActivity(MainActivity.class).setup().get();
        new Prefs(a).setStudentType(2);
        SettingsActivity s = Robolectric.buildActivity(SettingsActivity.class).setup().get();
        shadowOf(Looper.getMainLooper()).idle();
        shadowOf(Looper.getMainLooper()).idle();
        shoot(s.getWindow().getDecorView(), "settings-type-ar", H);
    }

    @Test
    public void studentTypeDialog() {
        MainActivity a = Robolectric.buildActivity(MainActivity.class).setup().get();
        SettingsActivity s = Robolectric.buildActivity(SettingsActivity.class).setup().get();
        shadowOf(Looper.getMainLooper()).idle();
        Dialog stale = ShadowDialog.getLatestDialog();
        if (stale != null && stale.isShowing()) {
            stale.dismiss();
        }
        s.findViewById(R.id.student_type_row).performClick();
        shadowOf(Looper.getMainLooper()).idle();
        Dialog dialog = ShadowDialog.getLatestDialog();
        if (dialog != null && dialog.isShowing()) {
            shoot(dialog.getWindow().getDecorView(), "type-dialog-ar", 900);
        } else {
            shoot(s.getWindow().getDecorView(), "type-dialog-ar", H);
        }
    }
}
