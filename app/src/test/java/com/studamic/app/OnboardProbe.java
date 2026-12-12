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

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, qualifiers = "ar")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class OnboardProbe {
    @Test
    public void onboardingFits() throws Exception {
        Activity a = Robolectric.buildActivity(androidx.appcompat.app.AppCompatActivity.class).setup().get();
        a.setTheme(R.style.Theme_Modaakara);
        View root = a.getLayoutInflater().inflate(R.layout.activity_onboarding, null, false);
        a.setContentView(root);
        org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle();
        root.measure(View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(2280, View.MeasureSpec.EXACTLY));
        root.layout(0, 0, 1080, 2280);
        View btn = root.findViewById(R.id.btn_drive_backup);
        System.out.println("PROBE2 root=" + root.getWidth() + "x" + root.getHeight()
                + " btn=" + btn.getWidth() + "x" + btn.getHeight() + " top=" + btn.getTop() + " bottom=" + btn.getBottom());
        Bitmap bmp = Bitmap.createBitmap(1080, 2280, Bitmap.Config.ARGB_8888);
        root.draw(new Canvas(bmp));
        FileOutputStream s = new FileOutputStream(new File("/tmp/probe-onboard.png"));
        bmp.compress(Bitmap.CompressFormat.PNG, 100, s); s.close();
    }
}
