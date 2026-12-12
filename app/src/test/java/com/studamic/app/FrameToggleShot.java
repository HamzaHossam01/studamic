package com.studamic.app;

import static org.robolectric.Shadows.shadowOf;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.os.Looper;
import android.view.View;

import com.studamic.app.data.Db;
import com.studamic.app.data.Prefs;
import com.studamic.app.ui.FramesActivity;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

import java.io.File;
import java.io.FileOutputStream;

/** The show-my-frame-in-groups toggle, rendered in both states. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, qualifiers = "w390dp-h844dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class FrameToggleShot {

    private static final int W = 1170;
    private static final int H = 2532;

    private void seed() {
        Db db = Db.get(RuntimeEnvironment.getApplication());
        long math = db.addSubject("رياضيات", 0xFF1E6BFF);
        long now = System.currentTimeMillis();
        for (int i = 0; i < 20; i++) {
            long start = now - (i + 1L) * 86_400_000L;
            long len = 9_000_000L;
            db.addSession(math, start, start + len, len, "strict");
        }
        new Prefs(RuntimeEnvironment.getApplication()).setFrameId("streak_7");
    }

    private void shoot(String path, boolean show) {
        new Prefs(RuntimeEnvironment.getApplication()).setShowFrame(show);
        FramesActivity activity = Robolectric.buildActivity(FramesActivity.class).setup().get();
        shadowOf(Looper.getMainLooper()).idle();
        shadowOf(Looper.getMainLooper()).idle();
        View decor = activity.getWindow().getDecorView();
        decor.measure(View.MeasureSpec.makeMeasureSpec(W, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(H, View.MeasureSpec.EXACTLY));
        decor.layout(0, 0, W, H);
        shadowOf(Looper.getMainLooper()).idle();
        Bitmap bitmap = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
        decor.draw(new Canvas(bitmap));
        try (FileOutputStream stream = new FileOutputStream(new File(path))) {
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    @Test
    public void toggleOn() {
        seed();
        shoot("/tmp/shot-frame-toggle-on.png", true);
    }

    @Test
    public void toggleOff() {
        seed();
        shoot("/tmp/shot-frame-toggle-off.png", false);
    }
}
