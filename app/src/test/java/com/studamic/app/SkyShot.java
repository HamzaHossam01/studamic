package com.studamic.app;

import static org.robolectric.Shadows.shadowOf;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.os.Looper;
import android.view.View;

import com.studamic.app.data.Db;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

import java.io.File;
import java.io.FileOutputStream;

/** The month sky with a full month of sessions, drawn as the screen shows it. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class SkyShot {

    private static final int W = 1080;
    private static final int H = 2280;

    @Test
    public void drawTheSky() throws Exception {
        Db db = Db.get(org.robolectric.RuntimeEnvironment.getApplication());
        long math = db.addSubject("رياضيات", 0xFF1E6BFF);
        long physics = db.addSubject("فيزياء", 0xFF7FC4FF);
        long now = System.currentTimeMillis();
        for (int i = 0; i < 22; i++) {
            long start = now - (i + 1L) * 86_400_000L;
            long len = 900_000L + (i % 5) * 1_200_000L;
            db.addSession(i % 2 == 0 ? math : physics, start, start + len, len,
                    i % 3 == 0 ? "strict" : "free");
        }
        com.studamic.app.ui.SkyActivity activity =
                Robolectric.buildActivity(com.studamic.app.ui.SkyActivity.class).setup().get();
        shadowOf(Looper.getMainLooper()).idle();
        shadowOf(Looper.getMainLooper()).idle();
        View decor = activity.getWindow().getDecorView();
        decor.measure(View.MeasureSpec.makeMeasureSpec(W, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(H, View.MeasureSpec.EXACTLY));
        decor.layout(0, 0, W, H);
        Bitmap bitmap = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bitmap);
        decor.draw(canvas);
        try (FileOutputStream stream = new FileOutputStream(new File("/tmp/shot-sky.png"))) {
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream);
        }
    }
}
