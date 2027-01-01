package com.studamic.app;

import static org.robolectric.Shadows.shadowOf;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.os.Looper;
import android.view.View;

import com.studamic.app.data.Prefs;
import com.studamic.app.ui.TabBar;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

import java.io.File;
import java.io.FileOutputStream;

/** The same screens turned on their side: nothing cut, nothing sitting on the tab bar. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, qualifiers = "ar-rEG-w844dp-h390dp-land-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class LandscapeShots {

    private static final int W = 1560;
    private static final int H = 720;

    private void save(View decor, String name) {
        decor.measure(View.MeasureSpec.makeMeasureSpec(W, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(H, View.MeasureSpec.EXACTLY));
        decor.layout(0, 0, W, H);
        Bitmap bitmap = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
        bitmap.eraseColor(0xFF0E1013);
        decor.draw(new Canvas(bitmap));
        try (FileOutputStream stream = new FileOutputStream(new File("/tmp/" + name + ".png"))) {
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
        System.out.println("LAND " + name);
    }

    private MainActivity open() {
        Prefs prefs = new Prefs(androidx.test.core.app.ApplicationProvider.getApplicationContext());
        prefs.setLanguageTag("ar");
        MainActivity activity = Robolectric.buildActivity(MainActivity.class).setup().get();
        shadowOf(Looper.getMainLooper()).idle();
        return activity;
    }

    @Test
    public void homeOnItsSide() {
        MainActivity activity = open();
        save(activity.getWindow().getDecorView(), "land-home-ar");
    }

    @Test
    public void groupsOnItsSide() {
        MainActivity activity = open();
        TabBar nav = activity.findViewById(R.id.bottom_nav);
        nav.setSelectedItemId(R.id.nav_groups);
        shadowOf(Looper.getMainLooper()).idle();
        save(activity.getWindow().getDecorView(), "land-groups-ar");
    }

    @Test
    public void onboardingOnItsSide() {
        Prefs prefs = new Prefs(androidx.test.core.app.ApplicationProvider.getApplicationContext());
        prefs.setLanguageTag("ar");
        com.studamic.app.ui.OnboardingActivity activity = Robolectric.buildActivity(
                com.studamic.app.ui.OnboardingActivity.class)
                .setup().get();
        shadowOf(Looper.getMainLooper()).idle();
        save(activity.getWindow().getDecorView(), "land-onboarding-ar");
    }
}
