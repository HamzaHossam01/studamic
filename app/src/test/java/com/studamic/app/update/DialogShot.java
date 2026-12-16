package com.studamic.app.update;

import static org.robolectric.Shadows.shadowOf;

import android.app.Dialog;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.os.Looper;
import android.view.View;

import com.studamic.app.MainActivity;
import com.studamic.app.R;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.shadows.ShadowDialog;

import java.io.File;
import java.io.FileOutputStream;
import java.lang.reflect.Constructor;
import java.lang.reflect.Method;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, qualifiers = "ar-w390dp-h844dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class DialogShot {

    /**
     * Every test here counts the dialogs the app opens. The quiet update check and the update
     * nudge also open one when the runner has network, which has nothing to do with these shots,
     * so they are marked as just done.
     */
    @org.junit.Before
    public void quietTheUpdater() {
        com.studamic.app.data.Prefs prefs = new com.studamic.app.data.Prefs(
                androidx.test.core.app.ApplicationProvider.getApplicationContext());
        prefs.setUpdateCheckedAt(System.currentTimeMillis());
        prefs.setUpdateReminderShownAt(System.currentTimeMillis());
    }

    @Test
    public void updateDialog() throws Exception {
        MainActivity a = Robolectric.buildActivity(MainActivity.class).setup().get();
        shadowOf(Looper.getMainLooper()).idle();
        Class<?> cls = Class.forName("com.studamic.app.update.Updater$Update");
        Constructor<?> ctor = cls.getDeclaredConstructor(int.class, String.class, String.class,
                String.class, long.class, long.class, String.class);
        ctor.setAccessible(true);
        Object update = ctor.newInstance(43, "v1.0.0", "https://example.com/Studamic.apk", "", 9615735L, 0L, null);
        Method prompt = Class.forName("com.studamic.app.update.Updater")
                .getDeclaredMethod("prompt", android.app.Activity.class, cls);
        prompt.setAccessible(true);
        prompt.invoke(null, a, update);
        shadowOf(Looper.getMainLooper()).idle();
        Dialog dialog = ShadowDialog.getLatestDialog();
        View decor = dialog.getWindow().getDecorView();
        decor.measure(View.MeasureSpec.makeMeasureSpec(1170, View.MeasureSpec.AT_MOST),
                View.MeasureSpec.makeMeasureSpec(2532, View.MeasureSpec.AT_MOST));
        int w = Math.max(1, decor.getMeasuredWidth());
        int h = Math.max(1, decor.getMeasuredHeight());
        decor.layout(0, 0, w, h);
        Bitmap bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        decor.draw(new Canvas(bmp));
        try (FileOutputStream out = new FileOutputStream(new File("/tmp/dialog.png"))) {
            bmp.compress(Bitmap.CompressFormat.PNG, 100, out);
        }
        System.out.println("PROBE dialog size " + w + "x" + h);
    }
}
