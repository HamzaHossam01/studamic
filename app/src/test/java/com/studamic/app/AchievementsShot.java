package com.studamic.app;

import static org.robolectric.Shadows.shadowOf;

import android.content.Context;
import android.content.res.Configuration;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.os.Looper;
import android.view.View;

import com.studamic.app.data.Db;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

import java.io.File;
import java.io.FileOutputStream;
import java.util.Locale;

/** The achievements page, drawn once in Arabic and once in English from the same data. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, qualifiers = "w390dp-h844dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class AchievementsShot {

    private static final int W = 1170;
    private static final int H = 2532;

    private void shoot(View decor, String name) {
        decor.measure(View.MeasureSpec.makeMeasureSpec(W, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(H, View.MeasureSpec.EXACTLY));
        decor.layout(0, 0, W, H);
        Bitmap bitmap = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bitmap);
        decor.draw(canvas);
        try (FileOutputStream stream = new FileOutputStream(new File("/tmp/ach-" + name + ".png"))) {
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    private void seed(Db db) {
        if (!db.subjects().isEmpty()) {
            return;
        }
        long math = db.addSubject("رياضيات", 0xFF1E6BFF);
        long physics = db.addSubject("فيزياء", 0xFF7FC4FF);
        long hour = 3_600_000L;
        long now = System.currentTimeMillis();
        // A long history far in the past, so the ladder is part-way up and today stays light.
        long old = now - 400L * 86_400_000L;
        db.addSession(math, old, old + 700L * hour, 700L * hour, "strict");
        db.addSession(physics, old + 86_400_000L, old + 86_400_000L + 420L * hour, 420L * hour, "free");
        // Today: seven hours, so the four and six hour daily badges are marked for today.
        long today = java.time.LocalDate.now().atStartOfDay(java.time.ZoneId.systemDefault())
                .toInstant().toEpochMilli();
        db.addSession(math, today + 9L * hour, today + 16L * hour, 7L * hour, "strict");
        // Three days ago: nine hours.
        long back = today - 3L * 86_400_000L;
        db.addSession(physics, back + 9L * hour, back + 18L * hour, 9L * hour, "free");
    }

    private void draw(String tag, boolean rtl) {
        Db db = Db.get(RuntimeEnvironment.getApplication());
        seed(db);
        new com.studamic.app.data.Prefs(RuntimeEnvironment.getApplication()).setLanguageTag(tag);
        Context base = RuntimeEnvironment.getApplication();
        Configuration config = new Configuration(base.getResources().getConfiguration());
        Locale locale = new Locale(tag);
        config.setLocale(locale);
        config.setLayoutDirection(locale);
        base.getResources().updateConfiguration(config, base.getResources().getDisplayMetrics());

        AchievementsActivity activity =
                Robolectric.buildActivity(AchievementsActivity.class).setup().get();
        shadowOf(Looper.getMainLooper()).idle();
        shadowOf(Looper.getMainLooper()).idle();
        System.out.println("ACH " + tag + " lifetimeMs=" + db.totalStudyMs()
                + " answered=" + db.answeredInvites());
        shoot(activity.getWindow().getDecorView(), tag);
    }

    @Test
    public void bothLanguages() {
        draw("ar", true);
        draw("en", false);
    }
}
