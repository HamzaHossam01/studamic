package com.studamic.app.ui;

import static org.robolectric.Shadows.shadowOf;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.os.Looper;
import android.view.View;

import com.studamic.app.AchievementsActivity;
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
import java.time.LocalDate;
import java.time.ZoneId;

/** The achievements screen as it looks with nothing reached, and with two things reached. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, qualifiers = "ar-rEG-w390dp-h844dp-notnight-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class AchievementsShot {

    private void shoot(String name, boolean seed) {
        Prefs prefs = new Prefs(RuntimeEnvironment.getApplication());
        prefs.setOnboardingDone(true);
        prefs.setAccountSetupDone(true);
        prefs.setProfileName("hh01");
        prefs.setLanguageTag("ar");
        prefs.setThemeName("notebook");
        Db db = Db.get(RuntimeEnvironment.getApplication());
        db.getWritableDatabase().delete("sessions", null, null);
        if (seed) {
            prefs.setLifetimeFloorMs(1_100L * 3_600_000L); // two ladder steps
            long subject = db.addSubject("رياضيات", 0xFF5B8DEF);
            ZoneId zone = ZoneId.systemDefault();
            LocalDate today = LocalDate.now();
            long from = today.atTime(9, 0).atZone(zone).toInstant().toEpochMilli();
            // four hours today: the first daily badge is reached
            db.addSession(subject, from, from + 4L * 3_600_000L, 4L * 3_600_000L, "strict");
        }
        if (seed) {
            org.junit.Assert.assertEquals("the seeded floor is stored", 1_100L * 3_600_000L,
                    new Prefs(RuntimeEnvironment.getApplication()).lifetimeFloorMs());
            org.junit.Assert.assertEquals("two steps reached",
                    2, com.studamic.app.util.Ladder.reached(1_100L * 3_600_000L));
        }
        AchievementsActivity activity =
                Robolectric.buildActivity(AchievementsActivity.class).setup().get();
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
    public void nothingReached() {
        shoot("achievements-empty-ar", false);
    }

    @Test
    public void twoThingsReached() {
        shoot("achievements-some-ar", true);
    }
}
