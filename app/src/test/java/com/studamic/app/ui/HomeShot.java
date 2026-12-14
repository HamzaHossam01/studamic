package com.studamic.app.ui;

import static org.robolectric.Shadows.shadowOf;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.os.Looper;
import android.view.View;

import com.studamic.app.MainActivity;
import com.studamic.app.R;
import com.studamic.app.data.Db;
import com.studamic.app.data.Prefs;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

import java.io.File;
import java.io.FileOutputStream;

/** The home screen as a person sees it, in each direction, captured from the real activity. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, qualifiers = "w390dp-h844dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class HomeShot {

    /** One fixture for all four renders: the same subjects and the same hours, every time. */
    private static boolean seeded;

    private void seed(MainActivity activity) {
        if (seeded) {
            return;
        }
        seeded = true;
        Db db = Db.get(activity);
        java.time.ZoneId zone = java.time.ZoneId.systemDefault();
        java.time.LocalDate today = java.time.LocalDate.now();
        long math = db.addSubject("رياضيات", 0xFF5B8DEF);
        long physics = db.addSubject("فيزياء", 0xFF5B8DEF);
        long t0 = today.atTime(9, 0).atZone(zone).toInstant().toEpochMilli();
        long t1 = today.atTime(10, 30).atZone(zone).toInstant().toEpochMilli();
        long t2 = today.atTime(12, 0).atZone(zone).toInstant().toEpochMilli();
        long y0 = today.minusDays(1).atTime(18, 0).atZone(zone).toInstant().toEpochMilli();
        long y1 = today.minusDays(1).atTime(19, 0).atZone(zone).toInstant().toEpochMilli();
        long d0 = today.minusDays(2).atTime(20, 0).atZone(zone).toInstant().toEpochMilli();
        long d1 = today.minusDays(2).atTime(21, 0).atZone(zone).toInstant().toEpochMilli();
        db.addSession(math, t0, t0 + 1_800_000L, 1_800_000L, "strict");
        db.addSession(physics, t1, t2, 5_400_000L, "strict");
        db.addSession(physics, y0, y1, 3_600_000L, "free");
        db.addSession(math, d0, d1, 3_600_000L, "strict");
    }

    private void shoot(String name, String language, String theme) {
        Prefs prefs = new Prefs(org.robolectric.RuntimeEnvironment.getApplication());
        prefs.setLanguageTag(language);
        prefs.setThemeName(theme);
        Db warm = Db.get(org.robolectric.RuntimeEnvironment.getApplication());
        if (!seeded) {
            seeded = true;
            java.time.ZoneId zone = java.time.ZoneId.systemDefault();
            java.time.LocalDate today = java.time.LocalDate.now();
            long math = warm.addSubject("رياضيات", 0xFF5B8DEF);
            long physics = warm.addSubject("فيزياء", 0xFF5B8DEF);
            long t0 = today.atTime(9, 0).atZone(zone).toInstant().toEpochMilli();
            long t1 = today.atTime(10, 30).atZone(zone).toInstant().toEpochMilli();
            long t2 = today.atTime(12, 40).atZone(zone).toInstant().toEpochMilli();
            long y0 = today.minusDays(1).atTime(18, 0).atZone(zone).toInstant().toEpochMilli();
            long y1 = today.minusDays(1).atTime(19, 0).atZone(zone).toInstant().toEpochMilli();
            long d0 = today.minusDays(2).atTime(20, 0).atZone(zone).toInstant().toEpochMilli();
            long d1 = today.minusDays(2).atTime(21, 0).atZone(zone).toInstant().toEpochMilli();
            warm.addSession(math, t0, t0 + 1_800_000L, 1_800_000L, "strict");
            warm.addSession(physics, t1, t2, 7_800_000L, "strict");
            warm.addSession(physics, y0, y1, 3_600_000L, "free");
            warm.addSession(math, d0, d1, 3_600_000L, "strict");
        }
        MainActivity activity = Robolectric.buildActivity(MainActivity.class).setup().get();
        shadowOf(Looper.getMainLooper()).idle();
        shadowOf(Looper.getMainLooper()).idle();
        shadowOf(Looper.getMainLooper()).idle();
        View root = activity.getWindow().getDecorView();
        root.measure(View.MeasureSpec.makeMeasureSpec(780, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(1688, View.MeasureSpec.EXACTLY));
        root.layout(0, 0, 780, 1688);
        Bitmap bitmap = Bitmap.createBitmap(780, 1688, Bitmap.Config.ARGB_8888);
        root.draw(new Canvas(bitmap));
        try (FileOutputStream stream = new FileOutputStream(new File("/tmp/" + name + ".png"))) {
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    @Test
    public void notebookArabic() {
        RuntimeEnvironment.setQualifiers("ar-rEG-w390dp-h844dp-notnight-xhdpi");
        shoot("home-ar-notebook", "ar", "notebook");
    }

    @Test
    public void quietArabic() {
        RuntimeEnvironment.setQualifiers("ar-rEG-w390dp-h844dp-night-xhdpi");
        shoot("home-ar-quiet", "ar", "quiet");
    }

    @Test
    public void agedArabic() {
        RuntimeEnvironment.setQualifiers("ar-rEG-w390dp-h844dp-notnight-xhdpi");
        shoot("home-ar-aged", "ar", "aged");
    }

    @Test
    public void graphiteArabic() {
        RuntimeEnvironment.setQualifiers("ar-rEG-w390dp-h844dp-night-xhdpi");
        shoot("home-ar-graphite", "ar", "graphite");
    }

    @Test
    public void notebookEnglish() {
        RuntimeEnvironment.setQualifiers("en-rUS-w390dp-h844dp-notnight-xhdpi");
        shoot("home-en-notebook", "en", "notebook");
    }

    @Test
    public void quietEnglish() {
        RuntimeEnvironment.setQualifiers("en-rUS-w390dp-h844dp-night-xhdpi");
        shoot("home-en-quiet", "en", "quiet");
    }

    @Test
    public void agedEnglish() {
        RuntimeEnvironment.setQualifiers("en-rUS-w390dp-h844dp-notnight-xhdpi");
        shoot("home-en-aged", "en", "aged");
    }

    @Test
    public void plainFaceArabic() {
        RuntimeEnvironment.setQualifiers("ar-rEG-w390dp-h844dp-notnight-xhdpi");
        new Prefs(org.robolectric.RuntimeEnvironment.getApplication()).setRuqaaFace(false);
        shoot("home-ar-notebook-plainface", "ar", "notebook");
        new Prefs(org.robolectric.RuntimeEnvironment.getApplication()).setRuqaaFace(true);
    }

    @Test
    public void graphiteEnglish() {
        RuntimeEnvironment.setQualifiers("en-rUS-w390dp-h844dp-night-xhdpi");
        shoot("home-en-graphite", "en", "graphite");
    }

}
