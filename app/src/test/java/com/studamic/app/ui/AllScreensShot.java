package com.studamic.app.ui;

import static org.robolectric.Shadows.shadowOf;

import android.app.Activity;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.os.Looper;
import android.view.View;

import com.studamic.app.AchievementsActivity;
import com.studamic.app.HistoryActivity;
import com.studamic.app.InstalledAppsActivity;
import com.studamic.app.MainActivity;
import com.studamic.app.R;
import com.studamic.app.SettingsActivity;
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

/** Every screen, rendered from the real app, in one theme and one language per test. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, qualifiers = "w390dp-h844dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class AllScreensShot {

    private void seed() {
        Db db = Db.get(RuntimeEnvironment.getApplication());
        // seed only an empty database, so every combination sees exactly the same fixture
        if (!db.dailyTotals().isEmpty()) {
            return;
        }
        java.time.ZoneId zone = java.time.ZoneId.systemDefault();
        java.time.LocalDate today = java.time.LocalDate.now();
        long math = db.addSubject("رياضيات", 0xFF1E6BFF);
        long physics = db.addSubject("فيزياء", 0xFF1E6BFF);
        long t0 = today.atTime(9, 0).atZone(zone).toInstant().toEpochMilli();
        long t1 = today.atTime(10, 30).atZone(zone).toInstant().toEpochMilli();
        long t2 = today.atTime(12, 40).atZone(zone).toInstant().toEpochMilli();
        long y0 = today.minusDays(1).atTime(18, 0).atZone(zone).toInstant().toEpochMilli();
        long y1 = today.minusDays(1).atTime(19, 0).atZone(zone).toInstant().toEpochMilli();
        db.addSession(math, t0, t0 + 1_800_000L, 1_800_000L, "strict");
        db.addSession(physics, t1, t2, 7_800_000L, "strict");
        db.addSession(physics, y0, y1, 3_600_000L, "free");
    }

    private void capture(Activity activity, String name) {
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

    private void idle() {
        shadowOf(Looper.getMainLooper()).idle();
        shadowOf(Looper.getMainLooper()).idle();
    }

    private void run(String theme, String language) {
        Prefs prefs = new Prefs(RuntimeEnvironment.getApplication());
        prefs.setLanguageTag(language);
        prefs.setThemeName(theme);
        seed();
        String suffix = theme + "-" + language;

        MainActivity main = Robolectric.buildActivity(MainActivity.class).setup().get();
        idle();
        capture(main, "s-home-" + suffix);
        int[] tabs = {R.id.nav_timer, R.id.nav_subjects, R.id.nav_planner, R.id.nav_groups,
                R.id.nav_stats};
        String[] names = {"timer", "subjects", "planner", "groups", "stats"};
        TabBar bar = main.findViewById(R.id.bottom_nav);
        for (int i = 0; i < tabs.length; i++) {
            bar.setSelectedItemId(tabs[i]);
            idle();
            capture(main, "s-" + names[i] + "-" + suffix);
        }

        capture(Robolectric.buildActivity(SettingsActivity.class).setup().get(), "s-settings-" + suffix);
        capture(Robolectric.buildActivity(HistoryActivity.class).setup().get(), "s-history-" + suffix);
        capture(Robolectric.buildActivity(AchievementsActivity.class).setup().get(),
                "s-achievements-" + suffix);
        capture(Robolectric.buildActivity(InstalledAppsActivity.class).setup().get(),
                "s-installed-" + suffix);
    }

    @Test
    public void notebookArabic() {
        RuntimeEnvironment.setQualifiers("ar-rEG-w390dp-h844dp-notnight-xhdpi");
        run("notebook", "ar");
    }

    @Test
    public void quietArabic() {
        RuntimeEnvironment.setQualifiers("ar-rEG-w390dp-h844dp-night-xhdpi");
        run("quiet", "ar");
    }

    @Test
    public void agedArabic() {
        RuntimeEnvironment.setQualifiers("ar-rEG-w390dp-h844dp-notnight-xhdpi");
        run("aged", "ar");
    }

    @Test
    public void graphiteArabic() {
        RuntimeEnvironment.setQualifiers("ar-rEG-w390dp-h844dp-night-xhdpi");
        run("graphite", "ar");
    }

    @Test
    public void notebookEnglish() {
        RuntimeEnvironment.setQualifiers("en-rUS-w390dp-h844dp-notnight-xhdpi");
        run("notebook", "en");
    }

    @Test
    public void quietEnglish() {
        RuntimeEnvironment.setQualifiers("en-rUS-w390dp-h844dp-night-xhdpi");
        run("quiet", "en");
    }

    @Test
    public void agedEnglish() {
        RuntimeEnvironment.setQualifiers("en-rUS-w390dp-h844dp-notnight-xhdpi");
        run("aged", "en");
    }

    @Test
    public void graphiteEnglish() {
        RuntimeEnvironment.setQualifiers("en-rUS-w390dp-h844dp-night-xhdpi");
        run("graphite", "en");
    }
}
