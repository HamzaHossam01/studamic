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

/** Measures the timer screen on its own and says how wide it actually lays out. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class TimerLayoutProbe {

    @Test
    public void timerLaysOutFullWidth() throws Exception {
        Activity activity = Robolectric.buildActivity(androidx.appcompat.app.AppCompatActivity.class)
                .setup().get();
        activity.setTheme(R.style.Theme_Modaakara);
        View root = activity.getLayoutInflater().inflate(R.layout.fragment_timer, null, false);
        root.measure(View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(2280, View.MeasureSpec.EXACTLY));
        root.layout(0, 0, 1080, 2280);
        View ring = root.findViewById(R.id.timer_ring);
        View time = root.findViewById(R.id.time_text);
        System.out.println("PROBE root=" + root.getWidth() + "x" + root.getHeight()
                + " ring=" + ring.getWidth() + "x" + ring.getHeight()
                + " ringLeft=" + ring.getLeft() + " time=" + time.getWidth());
        Bitmap bmp = Bitmap.createBitmap(1080, 2280, Bitmap.Config.ARGB_8888);
        root.draw(new Canvas(bmp));
        File out = new File("/tmp/probe-timer.png");
        FileOutputStream s = new FileOutputStream(out);
        bmp.compress(Bitmap.CompressFormat.PNG, 100, s);
        s.close();
    }
}
