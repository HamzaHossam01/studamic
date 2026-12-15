package com.studamic.app.ui;

import static org.robolectric.Shadows.shadowOf;

import android.app.Activity;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.os.Looper;
import android.view.View;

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

/** Only the screens the design review needs: the timer and settings. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, qualifiers = "w390dp-h844dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class SubsetShot {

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
        db.addCard(math, "ما هو القانون الثاني لنيوتن؟", "القوة = الكتلة × التسارع");
        db.addCard(math, "ما وحدة قياس القوة؟", "النيوتن");
        db.addCard(physics, "ما سرعة الضوء؟", "300,000 كم في الثانية");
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

    /** A layout on its own, for pieces that are not a screen of their own: the sheets, the
     * share card and the widget. Drawn in the same window size so they compare like for like. */
    private void captureLayout(Activity host, int layoutRes, String name, int width, int height) {
        View view = android.view.LayoutInflater.from(host).inflate(layoutRes, null, false);
        // the provider fills these at runtime, so the picture gets the same values by hand
        android.widget.TextView total = view.findViewById(R.id.widget_total);
        if (total != null) {
            total.setText(com.studamic.app.ui.Fmt.duration(3L * 3_600_000L + 40L * 60_000L));
            total.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP,
                    com.studamic.app.widget.StudamicWidgetProvider.totalTextSize(total.getText()));
        }
        android.widget.TextView subject = view.findViewById(R.id.widget_subject);
        if (subject != null) {
            subject.setText("فيزياء");
        }
        android.widget.FrameLayout holder = new android.widget.FrameLayout(host);
        holder.setBackgroundColor(com.studamic.app.ui.Tok.color(com.studamic.app.R.attr.tok_surface));
        holder.addView(view, new android.widget.FrameLayout.LayoutParams(
                android.widget.FrameLayout.LayoutParams.MATCH_PARENT,
                android.widget.FrameLayout.LayoutParams.WRAP_CONTENT));
        holder.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY));
        holder.layout(0, 0, width, height);
        Bitmap bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
        holder.draw(new Canvas(bitmap));
        try (FileOutputStream stream = new FileOutputStream(new File("/tmp/" + name + ".png"))) {
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    private void write(Bitmap bitmap, String name) {
        try (FileOutputStream stream = new FileOutputStream(new File("/tmp/" + name + ".png"))) {
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    /** The profile sheet as the app opens it: title, note, fields and the footer buttons. */
    /** Both states of the switch, side by side, so on and off can be judged at real size. */
    private void captureToggles(Activity host, String name) {
        com.studamic.app.ui.DesignToggle off = new com.studamic.app.ui.DesignToggle(host);
        com.studamic.app.ui.DesignToggle on = new com.studamic.app.ui.DesignToggle(host);
        on.setChecked(true);
        int w = (int) (200 * host.getResources().getDisplayMetrics().density);
        int h = (int) (60 * host.getResources().getDisplayMetrics().density);
        android.widget.FrameLayout frame = new android.widget.FrameLayout(host);
        frame.setBackgroundColor(com.studamic.app.ui.Tok.color(host, com.studamic.app.R.attr.tok_surface));
        android.widget.LinearLayout row = new android.widget.LinearLayout(host);
        row.setOrientation(android.widget.LinearLayout.HORIZONTAL);
        row.setGravity(android.view.Gravity.CENTER);
        row.addView(off);
        android.view.View gap = new android.view.View(host);
        gap.setLayoutParams(new android.widget.LinearLayout.LayoutParams(
                (int) (40 * host.getResources().getDisplayMetrics().density), 1));
        row.addView(gap);
        row.addView(on);
        frame.addView(row, new android.widget.FrameLayout.LayoutParams(w, h));
        frame.measure(android.view.View.MeasureSpec.makeMeasureSpec(w, android.view.View.MeasureSpec.EXACTLY),
                android.view.View.MeasureSpec.makeMeasureSpec(h, android.view.View.MeasureSpec.EXACTLY));
        frame.layout(0, 0, w, h);
        android.graphics.Bitmap bitmap = android.graphics.Bitmap.createBitmap(w, h,
                android.graphics.Bitmap.Config.ARGB_8888);
        frame.draw(new android.graphics.Canvas(bitmap));
        write(bitmap, name);
    }

    private void captureSheet(Activity host, String name) {
        androidx.appcompat.app.AlertDialog sheet = ProfileSheet.show(host);
        idle();
        View decor = sheet.getWindow().getDecorView();
        decor.measure(View.MeasureSpec.makeMeasureSpec(780, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(1600, View.MeasureSpec.AT_MOST));
        int w = Math.max(780, decor.getMeasuredWidth());
        int h = Math.max(1, decor.getMeasuredHeight());
        decor.layout(0, 0, w, h);
        Bitmap bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bitmap);
        canvas.drawColor(com.studamic.app.ui.Tok.color(com.studamic.app.R.attr.tok_surface));
        decor.draw(canvas);
        write(bitmap, name);
        sheet.dismiss();
    }

    /** The share card exactly as it is drawn for the share sheet. */
    private void captureShareCard(Activity host, String name) {
        try {
            com.studamic.app.data.Db db = Db.get(host);
            int streak = com.studamic.app.util.Streak.current(db, db.dailyTotals(),
                    db.protectedDays());
            File card = com.studamic.app.ui.SkyCard.render(host, db.allSessions(),
                    java.time.YearMonth.now(), streak);
            java.nio.file.Files.copy(card.toPath(),
                    new File("/tmp/" + name + ".png").toPath(),
                    java.nio.file.StandardCopyOption.REPLACE_EXISTING);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    /** The same screen with a day picked, so the switch from the week to the day is checked. */
    private void pickADay(MainActivity main, String suffix) {
        try {
            androidx.fragment.app.Fragment fragment =
                    main.getSupportFragmentManager().findFragmentByTag("stats");
            if (fragment == null) {
                return;
            }
            java.lang.reflect.Method pick = fragment.getClass()
                    .getDeclaredMethod("pickDay", java.time.LocalDate.class, long.class);
            pick.setAccessible(true);
            pick.invoke(fragment, java.time.LocalDate.now(), 0L);
            idle();
            capture(main, "t-statsday-" + suffix);
            // and a day with nothing on it, so the empty state is seen and not assumed
            pick.invoke(fragment, java.time.LocalDate.now().minusDays(3), 0L);
            idle();
            capture(main, "t-statsdayempty-" + suffix);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    /** A real finger on the calendar: the tap goes through the view's own touch handling. */
    private void tapDay(MainActivity main, java.time.YearMonth month, int date) {
        HeatmapView heat = main.findViewById(R.id.heatmap);
        float scaled = main.getResources().getDisplayMetrics().scaledDensity;
        float w = heat.getWidth();
        float h = heat.getHeight();
        float labelH = scaled * 20f;
        int firstCol = Fmt.weekdayColumn(month.atDay(1));
        int rows = (firstCol + month.lengthOfMonth() + 6) / 7;
        float cellW = w / 7f;
        float blockH = (h - labelH) / Math.max(1, rows);
        int cell = firstCol + date - 1;
        int col = cell % 7;
        int row = cell / 7;
        boolean rtl = heat.getLayoutDirection() == android.view.View.LAYOUT_DIRECTION_RTL;
        int slot = rtl ? 6 - col : col;
        float x = slot * cellW + cellW / 2f;
        float y = labelH + row * blockH + blockH / 2f;
        long t = android.os.SystemClock.uptimeMillis();
        heat.dispatchTouchEvent(android.view.MotionEvent.obtain(t, t,
                android.view.MotionEvent.ACTION_DOWN, x, y, 0));
        heat.dispatchTouchEvent(android.view.MotionEvent.obtain(t, t + 30,
                android.view.MotionEvent.ACTION_UP, x, y, 0));
        idle();
    }

    /** The label and the grid must always name the same month, so both are read back here. */
    private void checkMonthAgrees(MainActivity main, java.time.YearMonth expected) {
        HeatmapView heat = main.findViewById(R.id.heatmap);
        android.widget.TextView label = main.findViewById(R.id.month_label);
        String labelText = label == null ? "" : String.valueOf(label.getText());
        if (!expected.equals(heat.month())) {
            throw new AssertionError("grid shows " + heat.month() + " but should show " + expected);
        }
        if (!labelText.equals(Fmt.monthLabel(expected))) {
            throw new AssertionError("label says \"" + labelText + "\" over a "
                    + heat.month() + " grid");
        }
    }

    @Test
    public void calendarNav() {
        Prefs prefs = new Prefs(RuntimeEnvironment.getApplication());
        prefs.setLanguageTag("ar");
        prefs.setThemeName("notebook");
        seed();
        MainActivity main = Robolectric.buildActivity(MainActivity.class).setup().get();
        idle();
        TabBar bar = main.findViewById(R.id.bottom_nav);
        bar.setSelectedItemId(R.id.nav_stats);
        idle();
        java.time.YearMonth now = java.time.YearMonth.now();
        capture(main, "t-cal-dec");
        checkMonthAgrees(main, now);
        // a day with study on it: yesterday carries the seeded hour
        tapDay(main, now, java.time.LocalDate.now().minusDays(1).getDayOfMonth());
        capture(main, "t-cal-day-study");
        // a day with nothing on it: five days back, which the fixture never writes to
        tapDay(main, now, java.time.LocalDate.now().minusDays(5).getDayOfMonth());
        capture(main, "t-cal-day-empty");
        // one month forward, across the year boundary, then back
        main.findViewById(R.id.month_next).performClick();
        idle();
        capture(main, "t-cal-next");
        checkMonthAgrees(main, now.plusMonths(1));
        main.findViewById(R.id.month_prev).performClick();
        idle();
        main.findViewById(R.id.month_prev).performClick();
        idle();
        capture(main, "t-cal-prev");
        checkMonthAgrees(main, now.minusMonths(1));
        main.findViewById(R.id.month_next).performClick();
        idle();
        checkMonthAgrees(main, now);
    }

    /** The whole of a long screen in one picture, so every line can be read at once. */
    private void captureFull(Activity activity, String name) {
        android.view.ViewGroup content = activity.findViewById(android.R.id.content);
        android.view.View scroll = content.getChildAt(0);
        android.view.View inner = ((android.view.ViewGroup) scroll).getChildAt(0);
        int width = 780;
        inner.measure(android.view.View.MeasureSpec.makeMeasureSpec(width,
                        android.view.View.MeasureSpec.EXACTLY),
                android.view.View.MeasureSpec.makeMeasureSpec(0,
                        android.view.View.MeasureSpec.UNSPECIFIED));
        int height = Math.max(1, inner.getMeasuredHeight());
        Bitmap bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bitmap);
        canvas.drawColor(com.studamic.app.ui.Tok.color(com.studamic.app.R.attr.tok_surface));
        inner.layout(0, 0, width, height);
        inner.draw(canvas);
        write(bitmap, name);
    }

    @Test
    public void aboutScreen() {
        Prefs prefs = new Prefs(RuntimeEnvironment.getApplication());
        seed();
        for (String[] pair : new String[][]{{"ar", "notebook"}, {"en", "notebook"},
                {"ar", "quiet"}}) {
            prefs.setLanguageTag(pair[0]);
            prefs.setThemeName(pair[1]);
            Activity about = Robolectric.buildActivity(
                    com.studamic.app.AboutActivity.class).setup().get();
            idle();
            captureFull(about, "t-about-" + pair[1] + "-" + pair[0]);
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
        TabBar bar = main.findViewById(R.id.bottom_nav);
        capture(main, "t-home-" + suffix);
        captureToggles(main, "t-toggle-" + suffix);
        bar.setSelectedItemId(R.id.nav_timer);
        idle();
        capture(main, "t-timer-" + suffix);
        bar.setSelectedItemId(R.id.nav_subjects);
        idle();
        capture(main, "t-subjects-" + suffix);
        bar.setSelectedItemId(R.id.nav_planner);
        idle();
        capture(main, "t-planner-" + suffix);
        bar.setSelectedItemId(R.id.nav_stats);
        idle();
        capture(main, "t-stats-" + suffix);
        pickADay(main, suffix);
        bar.setSelectedItemId(R.id.nav_groups);
        idle();
        capture(main, "t-groups-" + suffix);
        capture(Robolectric.buildActivity(com.studamic.app.HistoryActivity.class).setup().get(),
                "t-history-" + suffix);
        capture(Robolectric.buildActivity(com.studamic.app.AchievementsActivity.class).setup().get(),
                "t-achievements-" + suffix);
        capture(Robolectric.buildActivity(com.studamic.app.ui.FlashcardsActivity.class).setup().get(),
                "t-cards-" + suffix);
        capture(Robolectric.buildActivity(com.studamic.app.ui.ReviewActivity.class).setup().get(),
                "t-review-" + suffix);
        capture(Robolectric.buildActivity(com.studamic.app.ui.SkyActivity.class).setup().get(),
                "t-sky-" + suffix);
        capture(Robolectric.buildActivity(com.studamic.app.InstalledAppsActivity.class).setup().get(),
                "t-apps-" + suffix);
        capture(Robolectric.buildActivity(com.studamic.app.ui.OnboardingActivity.class).setup().get(),
                "t-onboarding-" + suffix);
        Activity host = Robolectric.buildActivity(MainActivity.class).setup().get();
        captureSheet(host, "t-profile-" + suffix);
        captureShareCard(host, "t-sharecard-" + suffix);
        // the widget at the size a launcher actually gives it: 2 cells wide, 2 tall
        captureLayout(host, R.layout.widget_studamic, "t-widget-" + suffix, 300, 220);
        Activity settings = Robolectric.buildActivity(SettingsActivity.class).setup().get();
        capture(settings, "t-settings-" + suffix);
        // the appearance rows sit below the fold; scroll so they are in the same picture
        View content = settings.findViewById(android.R.id.content);
        if (content instanceof android.view.ViewGroup) {
            View scroll = ((android.view.ViewGroup) content).getChildAt(0);
            scroll.scrollTo(0, 760);
            idle();
        }
        capture(settings, "t-settings2-" + suffix);
        // the last rows (the crash log, next to the version) sit at the very end of the page
        if (content instanceof android.view.ViewGroup) {
            View scroll = ((android.view.ViewGroup) content).getChildAt(0);
            scroll.scrollTo(0, 100000);
            idle();
        }
        capture(settings, "t-settings3-" + suffix);
    }

    @Test
    public void arabicDay() {
        RuntimeEnvironment.setQualifiers("ar-rEG-w390dp-h844dp-notnight-xhdpi");
        run("notebook", "ar");
        run("aged", "ar");
    }

    @Test
    public void arabicNight() {
        RuntimeEnvironment.setQualifiers("ar-rEG-w390dp-h844dp-night-xhdpi");
        run("quiet", "ar");
        run("graphite", "ar");
    }

    @Test
    public void englishDay() {
        RuntimeEnvironment.setQualifiers("en-rUS-w390dp-h844dp-notnight-xhdpi");
        run("notebook", "en");
        run("aged", "en");
    }

    @Test
    public void englishNight() {
        RuntimeEnvironment.setQualifiers("en-rUS-w390dp-h844dp-night-xhdpi");
        run("graphite", "en");
    }
}
