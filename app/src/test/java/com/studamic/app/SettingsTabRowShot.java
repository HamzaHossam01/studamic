package com.studamic.app;

import static org.robolectric.Shadows.shadowOf;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.os.Looper;
import android.view.View;
import android.widget.ScrollView;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

import java.io.File;
import java.io.FileOutputStream;

/** The settings page scrolled to where the new tab-order row sits. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, qualifiers = "w390dp-h844dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class SettingsTabRowShot {

    private static final int W = 1170;
    private static final int H = 2532;

    @Test
    public void tabOrderRowIsVisible() {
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
        final ScrollView target = found;
        final View row = activity.findViewById(R.id.tab_order_row);
        target.post(() -> target.smoothScrollTo(0, row.getTop() - 300));
        shadowOf(Looper.getMainLooper()).idle();
        target.scrollTo(0, Math.max(0, row.getTop() - 300));
        shadowOf(Looper.getMainLooper()).idle();
        decor.measure(View.MeasureSpec.makeMeasureSpec(W, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(H, View.MeasureSpec.EXACTLY));
        decor.layout(0, 0, W, H);

        Bitmap bitmap = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
        decor.draw(new Canvas(bitmap));
        try (FileOutputStream stream = new FileOutputStream(new File("/tmp/shot-settings-tabrow.png"))) {
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }
}
