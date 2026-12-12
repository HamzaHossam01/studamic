package com.studamic.app;

import static org.robolectric.Shadows.shadowOf;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.os.Looper;
import android.view.View;

import com.studamic.app.data.Db;
import com.studamic.app.ui.FramesActivity;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

import java.io.File;
import java.io.FileOutputStream;

/** The frame gallery at 390dp, with real study history behind it. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, qualifiers = "w390dp-h844dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class FramesShot {

    private static final int W = 1170;
    private static final int H = 2532;

    @Test
    public void gallery() {
        Db db = Db.get(org.robolectric.RuntimeEnvironment.getApplication());
        long math = db.addSubject("رياضيات", 0xFF1E6BFF);
        long physics = db.addSubject("فيزياء", 0xFF7FC4FF);
        long now = System.currentTimeMillis();
        for (int i = 0; i < 40; i++) {
            long start = now - (i + 1L) * 86_400_000L;
            long len = 9_000_000L + (i % 5) * 1_800_000L;
            db.addSession(i % 2 == 0 ? math : physics, start, start + len, len,
                    i % 3 == 0 ? "strict" : "free");
        }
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
        try (FileOutputStream stream = new FileOutputStream(new File("/tmp/shot-frames.png"))) {
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    @Test
    public void fiftyFramesAndOneExclusive() {
        java.util.List<com.studamic.app.util.Frames.Frame> all =
                com.studamic.app.util.Frames.all();
        int normal = 0;
        java.util.Set<String> ids = new java.util.HashSet<>();
        for (com.studamic.app.util.Frames.Frame frame : all) {
            if (!ids.add(frame.id)) {
                throw new AssertionError("duplicate frame id: " + frame.id);
            }
            if (!frame.exclusive) {
                normal++;
            }
        }
        if (normal != 50) {
            throw new AssertionError("expected 50 earned frames, found " + normal);
        }
        if (com.studamic.app.util.Frames.visible(false).size() != 50) {
            throw new AssertionError("the developer frame must be hidden from everyone else");
        }
        if (com.studamic.app.util.Frames.visible(true).size() != 51) {
            throw new AssertionError("the developer sees his own frame too");
        }
    }
}
