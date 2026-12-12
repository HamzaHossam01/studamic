package com.studamic.app;

import android.app.Activity;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.view.View;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

import java.io.File;
import java.io.FileOutputStream;

/** Renders the screens converted to the shared button but not yet eyeballed. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, qualifiers = "ar")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class EdgeScreensShot {

    private static final int W = 1080;
    private static final int H = 2280;

    private void shot(Activity a, int layout, String name) throws Exception {
        a.setTheme(R.style.Theme_Modaakara);
        View root = a.getLayoutInflater().inflate(layout, null, false);
        a.setContentView(root);
        org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle();
        root.measure(View.MeasureSpec.makeMeasureSpec(W, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(H, View.MeasureSpec.EXACTLY));
        root.layout(0, 0, W, H);
        Bitmap bmp = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
        bmp.eraseColor(0xFF0B0F17);
        root.draw(new Canvas(bmp));
        try (FileOutputStream s = new FileOutputStream(new File("/tmp/" + name))) {
            bmp.compress(Bitmap.CompressFormat.PNG, 100, s);
        }
    }

    @Test
    public void crashScreen() throws Exception {
        Activity a = Robolectric.buildActivity(androidx.appcompat.app.AppCompatActivity.class).setup().get();
        shot(a, R.layout.activity_crash, "edge-crash.png");
    }

    @Test
    public void overlayScreen() throws Exception {
        Activity a = Robolectric.buildActivity(androidx.appcompat.app.AppCompatActivity.class).setup().get();
        shot(a, R.layout.activity_overlay, "edge-overlay.png");
    }

    @Test
    public void floatingTimer() throws Exception {
        Activity a = Robolectric.buildActivity(androidx.appcompat.app.AppCompatActivity.class).setup().get();
        a.setTheme(R.style.Theme_Modaakara);
        View root = a.getLayoutInflater().inflate(R.layout.view_floating_timer, null, false);
        root.measure(View.MeasureSpec.makeMeasureSpec(600, View.MeasureSpec.AT_MOST),
                View.MeasureSpec.makeMeasureSpec(900, View.MeasureSpec.AT_MOST));
        root.layout(0, 0, root.getMeasuredWidth(), root.getMeasuredHeight());
        Bitmap bmp = Bitmap.createBitmap(Math.max(1, root.getMeasuredWidth()),
                Math.max(1, root.getMeasuredHeight()), Bitmap.Config.ARGB_8888);
        bmp.eraseColor(0xFF0B0F17);
        root.draw(new Canvas(bmp));
        try (FileOutputStream s = new FileOutputStream(new File("/tmp/edge-floating.png"))) {
            bmp.compress(Bitmap.CompressFormat.PNG, 100, s);
        }
    }
}
