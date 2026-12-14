package com.studamic.app.ui;

import static org.robolectric.Shadows.shadowOf;

import android.app.Dialog;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.RectF;
import android.os.Looper;
import android.os.SystemClock;
import android.view.MotionEvent;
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
import org.robolectric.shadows.ShadowDialog;
import org.robolectric.shadows.ShadowSettings;

import java.io.File;
import java.io.FileOutputStream;
import java.util.List;

/**
 * The three pictures the review needs after Hamza's notes: the real Home, the star sheet for a
 * free session, and the timer with a session running and both switches on.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, qualifiers = "w390dp-h844dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class HomeFaultsShot {

    private void seed() {
        Db db = Db.get(RuntimeEnvironment.getApplication());
        if (!db.dailyTotals().isEmpty()) {
            return;
        }
        java.time.ZoneId zone = java.time.ZoneId.systemDefault();
        java.time.LocalDate today = java.time.LocalDate.now();
        long math = db.addSubject("رياضيات", 0xFF1E6BFF);
        long physics = db.addSubject("فيزياء", 0xFF1E6BFF);
        long t0 = today.atTime(9, 0).atZone(zone).toInstant().toEpochMilli();
        long t1 = today.atTime(12, 40).atZone(zone).toInstant().toEpochMilli();
        long y0 = today.minusDays(1).atTime(18, 0).atZone(zone).toInstant().toEpochMilli();
        // the middle session is the free one: no subject at all
        db.addSession(math, t0, t0 + 1_800_000L, 1_800_000L, "strict");
        db.addSession(0L, t1, t1 + 3_600_000L, 3_600_000L, "free");
        db.addSession(physics, y0, y0 + 3_600_000L, 3_600_000L, "strict");
    }

    private void capture(View root, String name) {
        root.measure(View.MeasureSpec.makeMeasureSpec(780, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(1688, View.MeasureSpec.EXACTLY));
        root.layout(0, 0, 780, 1688);
        Bitmap bitmap = Bitmap.createBitmap(780, 1688, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bitmap);
        canvas.drawColor(Tok.color(R.attr.tok_surface));
        root.draw(canvas);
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

        // 1. the real Home, first screen of the app
        MainActivity main = Robolectric.buildActivity(MainActivity.class).setup().get();
        idle();
        capture(main.getWindow().getDecorView(), "t-realhome-" + suffix);

        // 2. the sheet a free session opens
        Db db = Db.get(main);
        SkyView sky = main.findViewById(R.id.home_sky);
        List<Db.Session> sessions = db.sessionsBetween(
                System.currentTimeMillis() - 30L * 86_400_000L,
                System.currentTimeMillis() + 86_400_000L);
        sky.setSessions(sessions);
        sky.measure(View.MeasureSpec.makeMeasureSpec(700, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(420, View.MeasureSpec.EXACTLY));
        sky.layout(0, 0, 700, 420);
        sky.draw(new Canvas(Bitmap.createBitmap(700, 420, Bitmap.Config.ARGB_8888)));
        boolean rtl = sky.getLayoutDirection() == View.LAYOUT_DIRECTION_RTL;
        List<SkyView.Star> stars = SkyView.placeStars(new RectF(0, 0, 700, 420), sessions,
                rtl, java.time.YearMonth.now().lengthOfMonth());
        Db.Session free = null;
        for (Db.Session s : sessions) {
            if (s.subjectId == 0L) {
                free = s;
            }
        }
        if (free != null) {
            float targetX = Float.NaN;
            float targetY = Float.NaN;
            for (SkyView.Star star : stars) {
                if (star.session.id == free.id) {
                    targetX = star.x;
                    targetY = star.y;
                }
            }
            if (!Float.isNaN(targetX)) {
                long at = SystemClock.uptimeMillis();
                sky.dispatchTouchEvent(MotionEvent.obtain(at, at, MotionEvent.ACTION_DOWN,
                        targetX, targetY, 0));
                sky.dispatchTouchEvent(MotionEvent.obtain(at, at, MotionEvent.ACTION_UP,
                        targetX, targetY, 0));
                idle();
                Dialog dialog = ShadowDialog.getLatestDialog();
                if (dialog != null && dialog.isShowing()) {
                    View decor = dialog.getWindow().getDecorView();
                    decor.measure(View.MeasureSpec.makeMeasureSpec(760, View.MeasureSpec.AT_MOST),
                            View.MeasureSpec.makeMeasureSpec(1500, View.MeasureSpec.AT_MOST));
                    int w = Math.max(1, decor.getMeasuredWidth());
                    int h = Math.max(1, decor.getMeasuredHeight());
                    decor.layout(0, 0, w, h);
                    Bitmap bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
                    Canvas canvas = new Canvas(bitmap);
                    canvas.drawColor(Tok.color(R.attr.tok_surface));
                    decor.draw(canvas);
                    try (FileOutputStream stream = new FileOutputStream(
                            new File("/tmp/t-starfree-" + suffix + ".png"))) {
                        bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream);
                    } catch (Exception e) {
                        throw new RuntimeException(e);
                    }
                    dialog.dismiss();
                    idle();
                }
            }
        }

        // 3. a session running with both preferences on
        ShadowSettings.setCanDrawOverlays(true);
        prefs.setStrictFocus(true);
        prefs.setFloatingTimer(true);
        com.studamic.app.timer.TimerEngine engine =
                com.studamic.app.timer.TimerEngine.get(main);
        engine.start(main, db.subjects().get(0).id, db.subjects().get(0).name, "strict", "", true);
        idle();
        TabBar bar = main.findViewById(R.id.bottom_nav);
        bar.setSelectedItemId(R.id.nav_timer);
        idle();
        capture(main.getWindow().getDecorView(), "t-run-" + suffix);
    }

    @Test
    public void notebookArabic() {
        RuntimeEnvironment.setQualifiers("ar-rEG-w390dp-h844dp-notnight-xhdpi");
        run("notebook", "ar");
    }

    @Test
    public void notebookEnglish() {
        RuntimeEnvironment.setQualifiers("en-rUS-w390dp-h844dp-notnight-xhdpi");
        run("notebook", "en");
    }

    @Test
    public void quietArabic() {
        RuntimeEnvironment.setQualifiers("ar-rEG-w390dp-h844dp-night-xhdpi");
        run("quiet", "ar");
    }

    @Test
    public void quietEnglish() {
        RuntimeEnvironment.setQualifiers("en-rUS-w390dp-h844dp-night-xhdpi");
        run("quiet", "en");
    }
}
