package com.studamic.app;

import static org.robolectric.Shadows.shadowOf;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.os.Looper;
import android.view.View;

import com.studamic.app.data.Db;
import com.studamic.app.ui.TabBar;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

import java.io.File;
import java.io.FileOutputStream;

/** Every screen at 390dp, so the identity pass can compare them side by side. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, qualifiers = "en-w390dp-h844dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class AllScreensEnglishShot {

    private static final int W = 1170;
    private static final int H = 2532;

    private void shoot(View decor, String name) {
        decor.measure(View.MeasureSpec.makeMeasureSpec(W, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(H, View.MeasureSpec.EXACTLY));
        decor.layout(0, 0, W, H);
        Bitmap bitmap = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bitmap);
        decor.draw(canvas);
        try (FileOutputStream stream =
                     new FileOutputStream(new File("/tmp/en-" + name + ".png"))) {
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    @org.junit.Before
    public void englishUi() {
        new com.studamic.app.data.Prefs(
                androidx.test.core.app.ApplicationProvider.getApplicationContext())
                .setLanguageTag("en");
    }

    @Test
    public void everyTab() {
        MainActivity activity = Robolectric.buildActivity(MainActivity.class).setup().get();
        Db db = Db.get(activity);
        long math = db.addSubject("رياضيات", 0xFF1E6BFF);
        long physics = db.addSubject("فيزياء", 0xFF7FC4FF);
        long now = System.currentTimeMillis();
        for (int i = 0; i < 8; i++) {
            long start = now - (i + 1L) * 86_400_000L;
            long len = 1_500_000L + (i % 4) * 900_000L;
            db.addSession(i % 2 == 0 ? math : physics, start, start + len, len,
                    i % 3 == 0 ? "strict" : "free");
        }
        db.addTask(java.time.LocalDate.now().toString(), "اقرأ الفصل التالت");
        db.addTask(java.time.LocalDate.now().plusDays(1).toString(), "حل مسائل");

        TabBar nav = activity.findViewById(R.id.bottom_nav);
        int[] tabs = {R.id.nav_home, R.id.nav_timer, R.id.nav_subjects, R.id.nav_planner,
                R.id.nav_groups, R.id.nav_stats};
        String[] names = {"home", "timer", "subjects", "planner", "groups", "stats"};
        for (int i = 0; i < tabs.length; i++) {
            nav.setSelectedItemId(tabs[i]);
            shadowOf(Looper.getMainLooper()).idle();
            shadowOf(Looper.getMainLooper()).idle();
            shoot(activity.getWindow().getDecorView(), names[i]);
        }
    }

    @Test
    public void otherScreens() {
        SettingsActivity settings =
                Robolectric.buildActivity(SettingsActivity.class).setup().get();
        shadowOf(Looper.getMainLooper()).idle();
        shadowOf(Looper.getMainLooper()).idle();
        shoot(settings.getWindow().getDecorView(), "settings");

        com.studamic.app.ui.SkyActivity sky =
                Robolectric.buildActivity(com.studamic.app.ui.SkyActivity.class).setup().get();
        shadowOf(Looper.getMainLooper()).idle();
        shadowOf(Looper.getMainLooper()).idle();
        shoot(sky.getWindow().getDecorView(), "sky");

        HistoryActivity history =
                Robolectric.buildActivity(HistoryActivity.class).setup().get();
        shadowOf(Looper.getMainLooper()).idle();
        shadowOf(Looper.getMainLooper()).idle();
        shoot(history.getWindow().getDecorView(), "history");
    }
}
