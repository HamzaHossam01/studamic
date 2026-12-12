package com.studamic.app;

import static org.robolectric.Shadows.shadowOf;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.os.Looper;
import android.view.View;
import android.widget.ScrollView;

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

/** The same toggle on the settings page, rendered on and off. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, qualifiers = "w390dp-h844dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class FrameToggleSettingsShot {

    private static final int W = 1170;
    private static final int H = 2532;

    private void shootAt(String path, int rowId) {
        SettingsActivity activity = Robolectric.buildActivity(SettingsActivity.class).setup().get();
        shadowOf(Looper.getMainLooper()).idle();
        View decor = activity.getWindow().getDecorView();
        decor.measure(View.MeasureSpec.makeMeasureSpec(W, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(H, View.MeasureSpec.EXACTLY));
        decor.layout(0, 0, W, H);
        View root = activity.findViewById(android.R.id.content);
        ScrollView found = null;
        java.util.ArrayDeque<View> queue = new java.util.ArrayDeque<>();
        queue.add(root);
        while (!queue.isEmpty() && found == null) {
            View view = queue.poll();
            if (view instanceof ScrollView) {
                found = (ScrollView) view;
                break;
            }
            if (view instanceof android.view.ViewGroup) {
                android.view.ViewGroup group = (android.view.ViewGroup) view;
                for (int i = 0; i < group.getChildCount(); i++) {
                    queue.add(group.getChildAt(i));
                }
            }
        }
        if (found == null) {
            throw new AssertionError("no ScrollView in settings");
        }
        View row = activity.findViewById(rowId);
        found.scrollTo(0, Math.max(0, row.getTop() - 120));
        shadowOf(Looper.getMainLooper()).idle();
        decor.measure(View.MeasureSpec.makeMeasureSpec(W, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(H, View.MeasureSpec.EXACTLY));
        decor.layout(0, 0, W, H);
        Bitmap bitmap = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
        decor.draw(new Canvas(bitmap));
        try (FileOutputStream stream = new FileOutputStream(new File(path))) {
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    @Test
    public void settingsNameSaved() {
        new Prefs(RuntimeEnvironment.getApplication()).setProfileName("حمزة");
        new Prefs(RuntimeEnvironment.getApplication()).setStudentType(0);
        shootAt("/tmp/shot-settings-name-saved.png", R.id.profile_name_row);
    }

    @Test
    public void settingsNameEmpty() {
        new Prefs(RuntimeEnvironment.getApplication()).setProfileName("");
        shootAt("/tmp/shot-settings-name-empty.png", R.id.profile_name_row);
    }

    @Test
    public void settingsProfileRow() {
        shootAt("/tmp/shot-settings-profile-row.png", R.id.profile_edit_row);
    }

    private void shoot(String path, boolean show) {
        new Prefs(RuntimeEnvironment.getApplication()).setShowFrame(show);
        SettingsActivity activity = Robolectric.buildActivity(SettingsActivity.class).setup().get();
        shadowOf(Looper.getMainLooper()).idle();

        View decor = activity.getWindow().getDecorView();
        decor.measure(View.MeasureSpec.makeMeasureSpec(W, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(H, View.MeasureSpec.EXACTLY));
        decor.layout(0, 0, W, H);

        View root = activity.findViewById(android.R.id.content);
        ScrollView found = null;
        java.util.ArrayDeque<View> queue = new java.util.ArrayDeque<>();
        queue.add(root);
        while (!queue.isEmpty() && found == null) {
            View view = queue.poll();
            if (view instanceof ScrollView) {
                found = (ScrollView) view;
                break;
            }
            if (view instanceof android.view.ViewGroup) {
                android.view.ViewGroup group = (android.view.ViewGroup) view;
                for (int i = 0; i < group.getChildCount(); i++) {
                    queue.add(group.getChildAt(i));
                }
            }
        }
        if (found == null) {
            throw new AssertionError("no ScrollView in settings");
        }
        View row = activity.findViewById(R.id.frame_show_row);
        found.scrollTo(0, Math.max(0, row.getTop() - 260));
        shadowOf(Looper.getMainLooper()).idle();
        decor.measure(View.MeasureSpec.makeMeasureSpec(W, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(H, View.MeasureSpec.EXACTLY));
        decor.layout(0, 0, W, H);

        Bitmap bitmap = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
        decor.draw(new Canvas(bitmap));
        try (FileOutputStream stream = new FileOutputStream(new File(path))) {
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    @Test
    public void settingsOn() {
        shoot("/tmp/shot-settings-frame-on.png", true);
    }

    @Test
    public void settingsOff() {
        shoot("/tmp/shot-settings-frame-off.png", false);
    }
}
