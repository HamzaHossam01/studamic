package com.studamic.app;

import static org.robolectric.Shadows.shadowOf;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.os.Looper;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ScrollView;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

import java.io.File;
import java.io.FileOutputStream;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, qualifiers = "en-w390dp-h844dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class EnSiteShots {

    private static final int W = 1170;
    private static final int H = 2532;

    private void shoot(View decor, String name) {
        decor.measure(View.MeasureSpec.makeMeasureSpec(W, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(H, View.MeasureSpec.EXACTLY));
        decor.layout(0, 0, W, H);
        Bitmap bitmap = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
        decor.draw(new Canvas(bitmap));
        try (FileOutputStream stream =
                     new FileOutputStream(new File("/tmp/en-" + name + ".png"))) {
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    private static ScrollView find(View v) {
        if (v instanceof ScrollView) return (ScrollView) v;
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) {
                ScrollView s = find(g.getChildAt(i));
                if (s != null) return s;
            }
        }
        return null;
    }

    @Before
    public void englishUi() {
        new com.studamic.app.data.Prefs(
                androidx.test.core.app.ApplicationProvider.getApplicationContext())
                .setLanguageTag("en");
    }

    @Test
    public void tabOrder() {
        com.studamic.app.ui.TabOrderActivity a =
                Robolectric.buildActivity(com.studamic.app.ui.TabOrderActivity.class).setup().get();
        shadowOf(Looper.getMainLooper()).idle();
        shadowOf(Looper.getMainLooper()).idle();
        shoot(a.getWindow().getDecorView(), "tab-order");
    }

    @Test
    public void frames() {
        com.studamic.app.ui.FramesActivity a =
                Robolectric.buildActivity(com.studamic.app.ui.FramesActivity.class).setup().get();
        shadowOf(Looper.getMainLooper()).idle();
        shadowOf(Looper.getMainLooper()).idle();
        shoot(a.getWindow().getDecorView(), "frames");
    }

    @Test
    public void settingsBottom() {
        SettingsActivity a = Robolectric.buildActivity(SettingsActivity.class).setup().get();
        shadowOf(Looper.getMainLooper()).idle();
        shadowOf(Looper.getMainLooper()).idle();
        View decor = a.getWindow().getDecorView();
        decor.measure(View.MeasureSpec.makeMeasureSpec(W, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(H, View.MeasureSpec.EXACTLY));
        decor.layout(0, 0, W, H);
        ScrollView sc = find(decor);
        if (sc != null) {
            for (int i = 0; i < 4; i++) {
                sc.scrollTo(0, 100000);
                shadowOf(Looper.getMainLooper()).idle();
                sc.measure(View.MeasureSpec.makeMeasureSpec(W, View.MeasureSpec.EXACTLY),
                        View.MeasureSpec.makeMeasureSpec(H, View.MeasureSpec.EXACTLY));
                sc.layout(0, 0, W, H);
                shadowOf(Looper.getMainLooper()).idle();
            }
        }
        shoot(decor, "settings-bottom");
    }
}
