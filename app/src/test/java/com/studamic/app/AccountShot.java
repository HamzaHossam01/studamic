package com.studamic.app;

import static org.robolectric.Shadows.shadowOf;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.os.Looper;
import android.view.View;

import com.studamic.app.ui.AccountActivity;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

import java.io.File;
import java.io.FileOutputStream;

/** The first screen of a fresh install, in both languages. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, qualifiers = "ar-w390dp-h844dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class AccountShot {

    private void shoot(String name) {
        AccountActivity activity = Robolectric.buildActivity(AccountActivity.class).setup().get();
        shadowOf(Looper.getMainLooper()).idle();
        View decor = activity.getWindow().getDecorView();
        decor.measure(View.MeasureSpec.makeMeasureSpec(1170, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(2532, View.MeasureSpec.EXACTLY));
        decor.layout(0, 0, 1170, 2532);
        Bitmap bitmap = Bitmap.createBitmap(1170, 2532, Bitmap.Config.ARGB_8888);
        decor.draw(new Canvas(bitmap));
        try (FileOutputStream stream = new FileOutputStream(new File("/tmp/" + name + ".png"))) {
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    @Test
    public void arabic() {
        shoot("account-ar");
    }

    @Test
    @Config(sdk = 34, qualifiers = "en-w390dp-h844dp-xxhdpi")
    public void english() {
        new com.studamic.app.data.Prefs(
                androidx.test.core.app.ApplicationProvider.getApplicationContext())
                .setLanguageTag("en");
        shoot("account-en");
    }
}
