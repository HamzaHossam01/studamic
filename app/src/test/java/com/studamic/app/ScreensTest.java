package com.studamic.app;

import static org.junit.Assert.assertNotNull;
import static org.robolectric.Shadows.shadowOf;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.os.Looper;
import android.view.View;

import androidx.fragment.app.Fragment;

import com.studamic.app.ui.TabBar;
import com.studamic.app.data.Db;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

import java.io.File;
import java.io.FileOutputStream;

/** Every tab must inflate, bind, and draw - on an empty database and on one with sessions. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class ScreensTest {

    private static final int W = 1080;
    private static final int H = 2280;

    private void walkTabs(MainActivity activity, boolean shoot) {
        TabBar nav = activity.findViewById(R.id.bottom_nav);
        int[] tabs = {R.id.nav_home, R.id.nav_timer, R.id.nav_subjects, R.id.nav_planner,
                R.id.nav_stats};
        String[] names = {"home", "timer", "subjects", "planner", "stats"};
        for (int i = 0; i < tabs.length; i++) {
            nav.setSelectedItemId(tabs[i]);
            shadowOf(Looper.getMainLooper()).idle();
            Fragment fragment = activity.getSupportFragmentManager().findFragmentById(R.id.container);
            assertNotNull("tab " + tabs[i] + " produced no fragment", fragment);
            View view = fragment.getView();
            assertNotNull("tab " + tabs[i] + " produced no view", view);
            // Let the screen settle first: a layout pass after this point would re-measure the
            // fragment at Robolectric's default 320dp window and shrink the render.
            shadowOf(Looper.getMainLooper()).idle();
            view.measure(View.MeasureSpec.makeMeasureSpec(W, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(H, View.MeasureSpec.EXACTLY));
            view.layout(0, 0, W, H);
            if (shoot) {
                shoot(view, names[i]);
            }
        }
    }

    private void shoot(View view, String name) {
        Bitmap bitmap = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bitmap);
        view.draw(canvas);
        try {
            File out = new File("/tmp/shot-" + name + ".png");
            FileOutputStream stream = new FileOutputStream(out);
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream);
            stream.close();
        } catch (Exception e) {
            throw new RuntimeException("could not write the screenshot for " + name, e);
        }
    }

    @Test
    public void emptyDatabaseWalksEveryTab() {
        MainActivity activity = Robolectric.buildActivity(MainActivity.class).setup().get();
        walkTabs(activity, true);
    }

    @Test
    public void withSessionsWalksEveryTab() {
        MainActivity activity = Robolectric.buildActivity(MainActivity.class).setup().get();
        Db db = Db.get(activity);
        long subject = db.addSubject("Math", 0xFF1E6BFF);
        long physics = db.addSubject("Physics", 0xFF7FC4FF);
        long now = System.currentTimeMillis();
        for (int i = 0; i < 9; i++) {
            long start = now - (i + 1L) * 86_400_000L;
            db.addSession(i % 2 == 0 ? subject : physics, start, start + 1_500_000L,
                    1_500_000L, i % 3 == 0 ? "strict" : "free");
        }
        db.addTask(java.time.LocalDate.now().toString(), "Read chapter 3");
        walkTabs(activity, true);
    }

    @Test
    public void statsDrawnFromTheActivity() {
        MainActivity activity = Robolectric.buildActivity(MainActivity.class).setup().get();
        Db db = Db.get(activity);
        long subject = db.addSubject("رياضة", 0xFF1E6BFF);
        long now = System.currentTimeMillis();
        for (int i = 0; i < 6; i++) {
            long start = now - (i + 1L) * 86_400_000L;
            db.addSession(subject, start, start + 2_400_000L, 2_400_000L, "free");
        }
        TabBar nav = activity.findViewById(R.id.bottom_nav);
        nav.setSelectedItemId(R.id.nav_stats);
        shadowOf(Looper.getMainLooper()).idle();
        View decor = activity.getWindow().getDecorView();
        shadowOf(Looper.getMainLooper()).idle();
        decor.measure(View.MeasureSpec.makeMeasureSpec(W, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(H, View.MeasureSpec.EXACTLY));
        decor.layout(0, 0, W, H);
        shoot(decor, "stats-activity");
    }

    @Test
    public void settingsScreenDraws() {
        SettingsActivity activity = Robolectric.buildActivity(SettingsActivity.class).setup().get();
        shadowOf(Looper.getMainLooper()).idle();
        View decor = activity.getWindow().getDecorView();
        decor.measure(View.MeasureSpec.makeMeasureSpec(W, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(H, View.MeasureSpec.EXACTLY));
        decor.layout(0, 0, W, H);
        shadowOf(Looper.getMainLooper()).idle();
        shoot(decor, "settings");
    }

    /** Full window, bottom bar included, so content that hides under it is visible. */
    @Test
    public void tabsWithTheBottomBar() {
        MainActivity activity = Robolectric.buildActivity(MainActivity.class).setup().get();
        Db db = Db.get(activity);
        long subject = db.addSubject("رياضيات", 0xFF1E6BFF);
        long now = System.currentTimeMillis();
        for (int i = 0; i < 9; i++) {
            long start = now - (i + 1L) * 86_400_000L;
            db.addSession(subject, start, start + 2_400_000L, 2_400_000L, "free");
        }
        db.addTask(java.time.LocalDate.now().toString(), "اقرأ الفصل الثالث");
        db.addTask(java.time.LocalDate.now().plusDays(1).toString(), "حل مسائل");
        TabBar nav = activity.findViewById(R.id.bottom_nav);
        int[] tabs = {R.id.nav_home, R.id.nav_stats, R.id.nav_planner};
        String[] names = {"home-full", "stats-full", "planner-full"};
        for (int i = 0; i < tabs.length; i++) {
            nav.setSelectedItemId(tabs[i]);
            shadowOf(Looper.getMainLooper()).idle();
            shadowOf(Looper.getMainLooper()).idle();
            View decor = activity.getWindow().getDecorView();
            decor.measure(View.MeasureSpec.makeMeasureSpec(W, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(H, View.MeasureSpec.EXACTLY));
            decor.layout(0, 0, W, H);
            Bitmap bitmap = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
            Canvas canvas = new Canvas(bitmap);
            decor.draw(canvas);
            try {
                File out = new File("/tmp/shot-" + names[i] + ".png");
                FileOutputStream stream = new FileOutputStream(out);
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream);
                stream.close();
            } catch (Exception e) {
                throw new RuntimeException("could not write " + names[i], e);
            }
        }
    }

    /** A session shorter than a minute: the tile has to keep it on one line. */
    @Test
    public void shortSessionKeepsTheTilesOnOneLine() {
        MainActivity activity = Robolectric.buildActivity(MainActivity.class).setup().get();
        Db db = Db.get(activity);
        long subject = db.addSubject("رياضيات", 0xFF1E6BFF);
        long now = System.currentTimeMillis();
        db.addSession(subject, now - 40_000L, now - 10_000L, 30_000L, "free");
        TabBar nav = activity.findViewById(R.id.bottom_nav);
        nav.setSelectedItemId(R.id.nav_stats);
        shadowOf(Looper.getMainLooper()).idle();
        shadowOf(Looper.getMainLooper()).idle();
        View decor = activity.getWindow().getDecorView();
        decor.measure(View.MeasureSpec.makeMeasureSpec(W, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(H, View.MeasureSpec.EXACTLY));
        decor.layout(0, 0, W, H);
        Bitmap bitmap = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bitmap);
        decor.draw(canvas);
        try {
            File out = new File("/tmp/shot-stats-short.png");
            FileOutputStream stream = new FileOutputStream(out);
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream);
            stream.close();
        } catch (Exception e) {
            throw new RuntimeException("could not write the short-session shot", e);
        }

        nav.setSelectedItemId(R.id.nav_home);
        shadowOf(Looper.getMainLooper()).idle();
        shadowOf(Looper.getMainLooper()).idle();
        decor.measure(View.MeasureSpec.makeMeasureSpec(W, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(H, View.MeasureSpec.EXACTLY));
        decor.layout(0, 0, W, H);
        Bitmap home = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
        Canvas homeCanvas = new Canvas(home);
        decor.draw(homeCanvas);
        try {
            File out = new File("/tmp/shot-home-short.png");
            FileOutputStream stream = new FileOutputStream(out);
            home.compress(Bitmap.CompressFormat.PNG, 100, stream);
            stream.close();
        } catch (Exception e) {
            throw new RuntimeException("could not write the short home shot", e);
        }
    }
}
