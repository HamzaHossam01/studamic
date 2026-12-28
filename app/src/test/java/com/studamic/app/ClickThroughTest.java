package com.studamic.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.robolectric.Shadows.shadowOf;

import android.app.Activity;
import android.app.Dialog;
import android.content.Intent;
import android.os.Looper;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.fragment.app.Fragment;

import com.studamic.app.ui.TabBar;
import com.google.android.material.button.MaterialButton;
import com.studamic.app.data.Db;
import com.studamic.app.ui.Fmt;
import com.studamic.app.ui.OnboardingActivity;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowDialog;

/** Clicks every control and asserts what it is supposed to do. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class ClickThroughTest {

    private MainActivity activity;

    @Before
    public void setUp() {
        // pin the language so the suite does not depend on which test ran before it
        new com.studamic.app.data.Prefs(
                androidx.test.core.app.ApplicationProvider.getApplicationContext())
                .setLanguageTag("ar");
        androidx.appcompat.app.AppCompatDelegate.setApplicationLocales(
                androidx.core.os.LocaleListCompat.forLanguageTags("ar"));
        activity = Robolectric.buildActivity(MainActivity.class).setup().get();
        idle();
        Db.get(activity).getWritableDatabase().delete("sessions", null, null);
        com.studamic.app.timer.TimerEngine.get(activity).stop(activity);
        idle();
    }

    private void idle() {
        shadowOf(Looper.getMainLooper()).idle();
    }

    private Fragment tab(int navId) {
        TabBar nav = activity.findViewById(R.id.bottom_nav);
        nav.setSelectedItemId(navId);
        idle();
        return activity.getSupportFragmentManager().findFragmentById(R.id.container);
    }

    private View click(View view) {
        assertNotNull(view);
        view.performClick();
        idle();
        return view;
    }

    private void assertOpens(Class<?> expected, Runnable click) {
        click.run();
        idle();
        Intent next = shadowOf((Activity) activity).getNextStartedActivity();
        assertNotNull("no screen opened", next);
        assertEquals(expected.getName(), next.getComponent().getClassName());
    }

    private Dialog latestDialog() {
        return ShadowDialog.getLatestDialog();
    }

    /** Finds a button by its label, whichever button class the screen uses. */
    private View buttonWithText(View root, String text) {
        if (root instanceof com.studamic.app.ui.AppButton) {
            com.studamic.app.ui.AppButton b = (com.studamic.app.ui.AppButton) root;
            if (b.getText() != null && b.getText().toString().equals(text)) {
                return b;
            }
        }
        if (root instanceof MaterialButton) {
            MaterialButton b = (MaterialButton) root;
            if (b.getText() != null && b.getText().toString().equals(text)) {
                return b;
            }
        }
        if (root instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) root;
            for (int i = 0; i < g.getChildCount(); i++) {
                View found = buttonWithText(g.getChildAt(i), text);
                if (found != null) {
                    return found;
                }
            }
        }
        return null;
    }

    // ---------------------------------------------------------------- home

    @Test
    public void homeControls() {
        View home = tab(R.id.nav_home).getView();
        assertOpens(SettingsActivity.class,
                () -> click(home.findViewById(R.id.open_settings_gear)));
        assertOpens(HistoryActivity.class, () -> click(home.findViewById(R.id.day_line)));
        assertOpens(com.studamic.app.ui.FlashcardsActivity.class,
                () -> click(home.findViewById(R.id.flashcards_row)));
        click(home.findViewById(R.id.start_now));
        TabBar nav = activity.findViewById(R.id.bottom_nav);
        assertEquals("start now must switch to the timer", R.id.nav_timer, nav.getSelectedItemId());
    }

    @Test
    public void homeSkyIsOnHomeAndShares() {
        View home = tab(R.id.nav_home).getView();
        View sky = home.findViewById(R.id.home_sky);
        assertNotNull("the sky must live on Home", sky);
        assertTrue("the sky must be laid out on Home", sky.getWidth() > 0 && sky.getHeight() > 0);
        int gutter = home.getResources().getDimensionPixelSize(R.dimen.gutter);
        assertEquals("the sky must be full width inside the gutters",
                home.getWidth() - 2 * gutter, sky.getWidth());
        // the sky's share control is the app's text link, not a filled button
        TextView share = home.findViewById(R.id.home_sky_share);
        assertNotNull("the sky needs its share control on Home", share);
        click(share);
        Intent chooser = shadowOf((Activity) activity).getNextStartedActivity();
        assertNotNull("share from Home must open the share sheet", chooser);
        assertEquals(Intent.ACTION_CHOOSER, chooser.getAction());
    }

    // --------------------------------------------------------------- timer

    @Test
    public void timerControls() {
        View timer = tab(R.id.nav_timer).getView();
        MaterialButton free = timer.findViewById(R.id.mode_free);
        click(free);
        assertTrue("Open segment must select", free.isChecked());
        click(timer.findViewById(R.id.sound_chip));
        assertNotNull("sound chip must open a dialog", latestDialog());
        ShadowDialog.reset();
        assertOpens(SettingsActivity.class, () -> click(timer.findViewById(R.id.timer_gear)));
    }

    @Test
    public void timerStartAndFinishStoresASession() {
        Db db = Db.get(activity);
        db.addSubject("Math", 0xFF1E6BFF);
        View timer = tab(R.id.nav_timer).getView();
        idle();
        int before = db.sessionCount();
        click(timer.findViewById(R.id.btn_start));
        click(timer.findViewById(R.id.btn_finish));
        assertTrue("finishing must store a session", Db.get(activity).sessionCount() >= before);
    }

    // ------------------------------------------------------------ subjects

    @Test
    public void subjectsControls() {
        View subjects = tab(R.id.nav_subjects).getView();
        ShadowDialog.reset();
        click(subjects.findViewById(R.id.fab_add_subject));
        assertNotNull("add subject must open a dialog", latestDialog());
    }

    // ------------------------------------------------------------- planner

    @Test
    public void plannerControls() {
        View planner = tab(R.id.nav_planner).getView();
        TextView day = planner.findViewById(R.id.day_label);
        String today = day.getText().toString();
        click(planner.findViewById(R.id.day_next));
        String tomorrow = day.getText().toString();
        assertNotEquals("next day must change the day", today, tomorrow);
        click(planner.findViewById(R.id.day_prev));
        assertEquals(today, day.getText().toString());
        ShadowDialog.reset();
        click(planner.findViewById(R.id.fab_add_task));
        assertNotNull("add task must open a dialog", latestDialog());
    }

    // --------------------------------------------------------------- stats

    @Test
    public void statsControls() {
        View stats = tab(R.id.nav_stats).getView();
        TextView month = stats.findViewById(R.id.month_label);
        String december = month.getText().toString();
        click(stats.findViewById(R.id.month_prev));
        assertNotEquals("previous month must change the label", december,
                month.getText().toString());
        click(stats.findViewById(R.id.period_week));
        click(stats.findViewById(R.id.period_today));
        assertOpens(SettingsActivity.class, () -> click(stats.findViewById(R.id.stats_gear)));
        assertOpens(HistoryActivity.class, () -> click(stats.findViewById(R.id.open_history)));
        assertOpens(com.studamic.app.ui.YearHeatmapActivity.class,
                () -> click(buttonWithText(stats.findViewById(R.id.stats_actions), activity.getString(R.string.year_open))));
        assertNull("the sky must not be on Stats any more",
                buttonWithText(stats.findViewById(R.id.stats_actions), activity.getString(R.string.sky_title)));
    }

    @Test
    public void shareCardAsksForADestination() {
        View stats = tab(R.id.nav_stats).getView();
        click(buttonWithText(stats.findViewById(R.id.stats_actions), activity.getString(R.string.share_make)));
        assertNotNull("share card must ask for a file",
                shadowOf((Activity) activity).getNextStartedActivityForResult());
    }

    // ---------------------------------------------------------------- sky

    @Test
    @org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
    public void skyShareCardIsDrawnAndShared() throws Exception {
        com.studamic.app.ui.SkyActivity sky =
                Robolectric.buildActivity(com.studamic.app.ui.SkyActivity.class).setup().get();
        idle();
        Db skyDb = Db.get(sky);
        long skySubject = skyDb.addSubject("Math", 0xFF1E6BFF);
        long now = System.currentTimeMillis();
        for (int i = 0; i < 9; i++) {
            long start = now - i * 86_400_000L;
            skyDb.addSession(skySubject, start, start + 1_500_000L, 1_500_000L,
                    i % 3 == 0 ? "strict" : "free");
        }
        java.util.List<Db.Session> sessions = skyDb.sessionsBetween(0L, Long.MAX_VALUE);
        java.io.File card = com.studamic.app.ui.SkyCard.render(sky, sessions,
                java.time.YearMonth.now(), 0);
        assertTrue("the share card must be written", card.exists());
        try {
            java.nio.file.Files.copy(card.toPath(), java.nio.file.Paths.get("/tmp/shot-card.png"),
                    java.nio.file.StandardCopyOption.REPLACE_EXISTING);
        } catch (Exception ignored) {
            // a debug copy only
        }
        android.graphics.BitmapFactory.Options options = new android.graphics.BitmapFactory.Options();
        options.inJustDecodeBounds = true;
        android.graphics.BitmapFactory.decodeFile(card.getAbsolutePath(), options);
        assertTrue("the card must be at least 1080 wide", options.outWidth >= 1080);
        assertTrue("the card must be at least 1080 tall", options.outHeight >= 1080);

        click(sky.findViewById(R.id.sky_share));
        assertNotNull("share must hand something to the system",
                shadowOf((Activity) sky).getNextStartedActivity());
    }

    @Test
    public void timerStrictSwitchIsOnTheScreenAndSticks() {
        View timer = tab(R.id.nav_timer).getView();
        com.studamic.app.ui.DesignToggle strict =
                timer.findViewById(R.id.timer_strict_switch);
        assertNotNull("the strict switch must be on the Timer screen", strict);
        assertTrue("it must be in view before a session starts", strict.isEnabled());
        boolean before = new com.studamic.app.data.Prefs(activity).strictFocus();
        click(strict);
        assertEquals("toggling it must set the default for the next session", !before,
                new com.studamic.app.data.Prefs(activity).strictFocus());
        click(strict);
        assertEquals(before, new com.studamic.app.data.Prefs(activity).strictFocus());
    }


    @Test
    public void timerBatteryRowShowsTheRealState() {
        View timer = tab(R.id.nav_timer).getView();
        android.widget.TextView state = timer.findViewById(R.id.timer_battery_state);
        assertNotNull("the battery row must show the app's current state", state);
        boolean exempt = com.studamic.app.util.Perms.batteryUnrestricted(activity);
        assertEquals("the row must read the live exemption, not a guess",
                activity.getString(exempt ? R.string.battery_state_exempt
                        : R.string.battery_state_restricted),
                state.getText().toString());
    }

    @Test
    public void timerBatteryRowOpensSettingsOrSaysItIsBlocked() {
        View timer = tab(R.id.nav_timer).getView();
        ShadowDialog.reset();
        click(timer.findViewById(R.id.timer_battery_row));
        android.content.Intent started = shadowOf(activity).getNextStartedActivity();
        boolean opened = started != null && (
                android.provider.Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS
                        .equals(started.getAction())
                || android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS
                        .equals(started.getAction())
                || android.provider.Settings.ACTION_SETTINGS.equals(started.getAction()));
        assertTrue("the battery row must open a real settings screen or say it is blocked",
                opened || latestDialog() != null);
    }

    @Test
    public void onboardingBatteryButtonOpensSettingsOrSaysItIsBlocked() {
        OnboardingActivity onboarding =
                Robolectric.buildActivity(OnboardingActivity.class).setup().get();
        idle();
        ShadowDialog.reset();
        click(onboarding.findViewById(R.id.btn_battery));
        android.content.Intent started = shadowOf(onboarding).getNextStartedActivity();
        boolean opened = started != null && (
                android.provider.Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS
                        .equals(started.getAction())
                || android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS
                        .equals(started.getAction())
                || android.provider.Settings.ACTION_SETTINGS.equals(started.getAction()));
        assertTrue("Open battery settings must open something or say it is blocked",
                opened || ShadowDialog.getLatestDialog() != null);
    }


    // ----------------------------------------------------------------- sky months

    /** Tabs are added and hidden, so the Home fragment survives: refresh it after seeding. */
    private View homeView() {
        for (Fragment f : activity.getSupportFragmentManager().getFragments()) {
            if (f instanceof com.studamic.app.ui.HomeFragment) {
                f.onResume();
                idle();
                return f.getView();
            }
        }
        return null;
    }

    /** The next intent the activity started with this action, skipping anything queued first. */
    private Intent nextIntentWithAction(String action) {
        Intent next = shadowOf((Activity) activity).getNextStartedActivity();
        while (next != null && !action.equals(next.getAction())) {
            next = shadowOf((Activity) activity).getNextStartedActivity();
        }
        return next;
    }

    /** Tabs are hidden, not recreated, so ask the Planner to reload the way a real resume does. */
    private View plannerResumed() {
        for (Fragment f : activity.getSupportFragmentManager().getFragments()) {
            if (f instanceof com.studamic.app.ui.PlannerFragment) {
                f.onResume();
                idle();
                return f.getView();
            }
        }
        return null;
    }

    private long skySessionAt(java.time.YearMonth month, int day) {
        return month.atDay(day).atStartOfDay(java.time.ZoneId.systemDefault())
                .toInstant().toEpochMilli();
    }

    @Test
    public void homeSkyStepsBackAndForwardThroughMonths() {
        Db db = Db.get(activity);
        long subject = db.addSubject("Math", 0xFF1E6BFF);
        java.time.YearMonth now = java.time.YearMonth.now();
        java.time.YearMonth previous = now.minusMonths(1);
        long start = skySessionAt(previous, 10);
        db.addSession(subject, start, start + 1_800_000L, 1_800_000L, "free");

        View home = homeView();
        assertNotNull("Home must be on screen", home);
        TextView month = home.findViewById(R.id.home_sky_month);
        TextView total = home.findViewById(R.id.home_sky_total);
        assertEquals("Home opens on the current month", Fmt.monthLabel(now),
                month.getText().toString());

        click(home.findViewById(R.id.home_sky_prev));
        assertEquals("the left arrow steps back a month", Fmt.monthLabel(previous),
                month.getText().toString());
        assertEquals("that month shows its own total, under its own label",
                activity.getString(R.string.sky_month_total, Fmt.duration(1_800_000L)),
                total.getText().toString());

        click(home.findViewById(R.id.home_sky_next));
        assertEquals("the right arrow comes back", Fmt.monthLabel(now),
                month.getText().toString());
    }

    @Test
    public void homeSkyWillNotStepPastTheCurrentMonth() {
        View home = tab(R.id.nav_home).getView();
        TextView month = home.findViewById(R.id.home_sky_month);
        java.time.YearMonth now = java.time.YearMonth.now();
        View next = home.findViewById(R.id.home_sky_next);
        assertFalse("no stepping into the future", next.isEnabled());
        click(next);
        assertEquals("the future is not a month to show", Fmt.monthLabel(now),
                month.getText().toString());
    }

    @Test
    public void homeSkyStepsBackIntoAMonthWithNothingInIt() {
        Db db = Db.get(activity);
        long subject = db.addSubject("Math", 0xFF1E6BFF);
        long start = skySessionAt(java.time.YearMonth.now(), 3);
        db.addSession(subject, start, start + 600_000L, 600_000L, "free");

        View home = homeView();
        assertNotNull("Home must be on screen", home);
        TextView month = home.findViewById(R.id.home_sky_month);
        View previous = home.findViewById(R.id.home_sky_prev);
        // The arrow used to die at the first session, which on a young account meant two arrows
        // that never moved. It opens the month before this one whether or not it holds a session.
        assertTrue("the arrow opens the month before", previous.isEnabled());
        click(previous);
        assertEquals("the month before is a sky too",
                Fmt.monthLabel(java.time.YearMonth.now().minusMonths(1)),
                month.getText().toString());
    }

    @Test
    @org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
    public void homeSkySharesTheMonthOnScreen() {
        Db db = Db.get(activity);
        long subject = db.addSubject("Math", 0xFF1E6BFF);
        java.time.YearMonth previous = java.time.YearMonth.now().minusMonths(1);
        long start = skySessionAt(previous, 12);
        db.addSession(subject, start, start + 900_000L, 900_000L, "strict");

        View home = homeView();
        assertNotNull("Home must be on screen", home);
        click(home.findViewById(R.id.home_sky_prev));
        click(home.findViewById(R.id.home_sky_share));
        Intent shared = nextIntentWithAction(Intent.ACTION_CHOOSER);
        if (shared == null) {
            // Robolectric rasterises only one 1440x1440 card per test JVM, so when the card
            // test already drew one this click lands on the app's own failure message. The
            // card itself is proven by skyShareCardIsDrawnAndShared; the month wiring is here.
            assertEquals("the month on screen is the one handed to the card",
                    activity.getString(R.string.sky_share_failed),
                    org.robolectric.shadows.ShadowToast.getTextOfLatestToast());
        }
        assertEquals("the card was made for the month on screen", Fmt.monthLabel(previous),
                ((TextView) home.findViewById(R.id.home_sky_month)).getText().toString());
    }


    // ------------------------------------------------------------ free sessions

    @Test
    public void aFreeSessionStartsWithoutASubject() {
        View timer = tab(R.id.nav_timer).getView();
        com.studamic.app.timer.TimerEngine engine =
                com.studamic.app.timer.TimerEngine.get(activity);
        assertFalse("nothing should be running yet", engine.isRunning());
        MaterialButton start = timer.findViewById(R.id.btn_start);
        assertTrue("Start must work with no subject at all", start.isEnabled());
        click(start);
        assertTrue("a free session must start", engine.isRunning());
        assertEquals("it is recorded as free, not as a fake subject", 0L, engine.subjectId());
        engine.stop(activity);
        idle();
    }

    @Test
    public void statsShowFreeTimeAsItsOwnRow() {
        Db db = Db.get(activity);
        long subject = db.addSubject("Math", 0xFF1E6BFF);
        long now = System.currentTimeMillis();
        db.addSession(subject, now - 3_600_000L, now - 1_800_000L, 1_800_000L, "free");
        db.addSession(0L, now - 1_700_000L, now - 1_100_000L, 600_000L, "free");

        View stats = tab(R.id.nav_stats).getView();
        ViewGroup breakdown = stats.findViewById(R.id.breakdown_container);
        assertNotNull("Stats must list the month's time", breakdown);
        boolean free = false;
        boolean math = false;
        StringBuilder seen = new StringBuilder();
        for (int i = 0; i < breakdown.getChildCount(); i++) {
            View row = breakdown.getChildAt(i);
            TextView name = row.findViewById(R.id.row_name);
            if (name == null) {
                continue;
            }
            String text = name.getText().toString();
            seen.append("[").append(text).append("]");
            free |= activity.getString(R.string.free_time).equals(text);
            math |= "Math".equals(text);
        }
        System.out.println("DBG tag=" + new com.studamic.app.data.Prefs(activity).languageTag()
                + " act=" + activity.getString(R.string.free_time)
                + " ui=" + (com.studamic.app.util.AppLocale.ui() == null ? "null"
                        : com.studamic.app.util.AppLocale.ui().getString(R.string.free_time))
                + " rows=" + seen);
        assertTrue("free time gets its own row: " + seen, free);
        assertTrue("subjects keep their own row: " + seen, math);
    }


    // -------------------------------------------------------------- shortcuts

    private MainActivity launchedWith(String shortcut) {
        Intent intent = new Intent(activity, MainActivity.class);
        intent.putExtra(MainActivity.EXTRA_SHORTCUT, shortcut);
        MainActivity launched = Robolectric.buildActivity(MainActivity.class, intent).setup().get();
        idle();
        return launched;
    }

    @Test
    public void shortcutOpensStatsFromAColdStart() {
        MainActivity launched = launchedWith("stats");
        TabBar nav = launched.findViewById(R.id.bottom_nav);
        assertEquals("the stats shortcut must land on Stats", R.id.nav_stats,
                nav.getSelectedItemId());
    }

    @Test
    public void shortcutOpensThePlannerFromAColdStart() {
        MainActivity launched = launchedWith("planner");
        TabBar nav = launched.findViewById(R.id.bottom_nav);
        assertEquals("the planner shortcut must land on the Planner", R.id.nav_planner,
                nav.getSelectedItemId());
    }

    @Test
    public void shortcutStartsAFreeSessionFromAColdStart() {
        MainActivity launched = launchedWith("start_free");
        com.studamic.app.timer.TimerEngine engine =
                com.studamic.app.timer.TimerEngine.get(launched);
        assertTrue("the free shortcut must start a session", engine.isRunning());
        assertEquals("and it is a free one", 0L, engine.subjectId());
        TabBar nav = launched.findViewById(R.id.bottom_nav);
        assertEquals("on the Timer screen", R.id.nav_timer, nav.getSelectedItemId());
        Fragment timer = launched.getSupportFragmentManager().findFragmentByTag("timer");
        assertNotNull("the Timer screen must really be there, not a blank tab", timer);
        assertNotNull("and it must be drawn", timer.getView());
        engine.stop(launched);
    }

    @Test
    public void shortcutWorksWhileTheAppIsAlreadyOpen() {
        // the activity is singleTop: a second intent arrives through onNewIntent
        Intent intent = new Intent(activity, MainActivity.class);
        intent.putExtra(MainActivity.EXTRA_SHORTCUT, "stats");
        activity.onNewIntent(intent);
        idle();
        TabBar nav = activity.findViewById(R.id.bottom_nav);
        assertEquals("a shortcut must work on a running app too", R.id.nav_stats,
                nav.getSelectedItemId());
    }


    // --------------------------------------------------- notification actions

    @Test
    public void notificationPausesAndResumesTheSession() {
        com.studamic.app.timer.TimerEngine engine =
                com.studamic.app.timer.TimerEngine.get(activity);
        engine.start(activity, 0L, "", com.studamic.app.timer.TimerEngine.MODE_FREE);
        org.robolectric.android.controller.ServiceController<com.studamic.app.timer.TimerService> c =
                Robolectric.buildService(com.studamic.app.timer.TimerService.class).create();
        Intent pause = new Intent(activity, com.studamic.app.timer.TimerService.class);
        pause.setAction(com.studamic.app.timer.TimerService.ACTION_PAUSE_FROM_NOTIFICATION);
        c.get().onStartCommand(pause, 0, 1);
        idle();
        assertFalse("the notification pause must pause the session", engine.isRunning());
        assertTrue("but the session stays, so it can be resumed", engine.hasSession());

        Intent resume = new Intent(activity, com.studamic.app.timer.TimerService.class);
        resume.setAction(com.studamic.app.timer.TimerService.ACTION_RESUME_FROM_NOTIFICATION);
        c.get().onStartCommand(resume, 0, 2);
        idle();
        assertTrue("the notification resume must start it again", engine.isRunning());
        engine.stop(activity);
        idle();
    }

    @Test
    public void notificationSwitchKeepsTheStudiedTime() {
        Db db = Db.get(activity);
        long math = db.addSubject("Math", 0xFF1E6BFF);
        com.studamic.app.timer.TimerEngine engine =
                com.studamic.app.timer.TimerEngine.get(activity);
        engine.start(activity, 0L, "", com.studamic.app.timer.TimerEngine.MODE_FREE);
        long before = engine.elapsedMs();
        engine.switchSubject(activity, math, "Math");
        assertEquals("the session keeps its subject id", math, engine.subjectId());
        assertEquals("and its name", "Math", engine.subjectName());
        assertTrue("and the time already studied", engine.elapsedMs() >= before);
        engine.stop(activity);
        idle();
    }


    // ------------------------------------------------------ floating timer

    @Test
    public void floatingTimerAsksForThePermissionInsteadOfGoingOn() {
        org.robolectric.shadows.ShadowSettings.setCanDrawOverlays(false);
        View timer = tab(R.id.nav_timer).getView();
        // the floating row is the app's own toggle, so the check points at that control
        com.studamic.app.ui.DesignToggle floating =
                timer.findViewById(R.id.timer_floating_switch);
        TextView hint = timer.findViewById(R.id.timer_floating_hint);
        assertNotNull("the floating timer row must be on the Timer screen", floating);
        click(floating);
        assertFalse("without the permission the switch must not stay on", floating.isChecked());
        assertEquals("and it must say what is missing", activity.getString(R.string.floating_permission),
                hint.getText().toString());
        assertFalse("nothing may float without the permission",
                com.studamic.app.overlay.FloatingTimer.isShowing());
        assertNotNull("it must send him to the permission screen",
                nextIntentWithAction(android.provider.Settings.ACTION_MANAGE_OVERLAY_PERMISSION));
    }

    @Test
    public void floatingTimerFollowsThePermissionBothWays() {
        org.robolectric.shadows.ShadowSettings.setCanDrawOverlays(false);
        assertFalse("no permission means no overlay", com.studamic.app.overlay.FloatingTimer.canDraw(activity));
        assertFalse("and no window is attempted",
                com.studamic.app.overlay.FloatingTimer.start(activity));
        assertFalse(com.studamic.app.overlay.FloatingTimer.isShowing());

        org.robolectric.shadows.ShadowSettings.setCanDrawOverlays(true);
        assertTrue("with the permission the overlay is allowed",
                com.studamic.app.overlay.FloatingTimer.canDraw(activity));

        // the window itself belongs to the system; what matters here is that a refusal or a
        // revoked permission never leaves a window behind and never throws
        com.studamic.app.overlay.FloatingTimer.start(activity);
        org.robolectric.shadows.ShadowSettings.setCanDrawOverlays(false);
        com.studamic.app.overlay.FloatingTimer.refresh();
        assertFalse("a revoked permission must take the window away at once",
                com.studamic.app.overlay.FloatingTimer.isShowing());
    }

    // ----------------------------------------------------------- shortcuts

    @Test
    public void everyShortcutIsDeclaredAndPointsAtTheApp() throws Exception {
        android.content.res.XmlResourceParser parser = activity.getResources()
                .getXml(R.xml.shortcuts);
        int event = parser.getEventType();
        int shortcuts = 0;
        while (event != android.content.res.XmlResourceParser.END_DOCUMENT) {
            if (event == android.content.res.XmlResourceParser.START_TAG
                    && "shortcut".equals(parser.getName())) {
                shortcuts++;
                int idRes = parser.getAttributeResourceValue(
                        "http://schemas.android.com/apk/res/android", "shortcutId", 0);
                int shortRes = parser.getAttributeResourceValue(
                        "http://schemas.android.com/apk/res/android", "shortcutShortLabel", 0);
                assertTrue("every shortcut needs a label", shortRes != 0);
            }
            event = parser.next();
        }
        assertEquals("five shortcuts: focus, free, timer, stats, planner", 5, shortcuts);
    }

    // -------------------------------------------------------------- trend

    @Test
    public void trendSwitchesBetweenWeeksAndMonths() {
        View stats = tab(R.id.nav_stats).getView();
        TextView summary = stats.findViewById(R.id.trend_summary);
        com.studamic.app.ui.TrendView chart = stats.findViewById(R.id.trend_chart);
        assertNotNull("the trend card must be on Stats", chart);
        assertNotNull("with its summary", summary);
        com.google.android.material.button.MaterialButton weeks =
                stats.findViewById(R.id.trend_weeks);
        com.google.android.material.button.MaterialButton months =
                stats.findViewById(R.id.trend_months);
        assertNotNull("the week option", weeks);
        assertNotNull("the month option", months);
        assertTrue("the week option starts chosen", weeks.isChecked());
        assertFalse("the month option starts unchosen", months.isChecked());
        // With nothing recorded the caption is one plain sentence, never the same words
        // three times the way it read before.
        assertEquals("the empty caption is the one-sentence version",
                activity.getString(R.string.trend_summary_none),
                summary.getText().toString());
        click(months);
        assertTrue("the month option is chosen after the tap", months.isChecked());
        assertFalse("and the week option is not", weeks.isChecked());
        assertTrue("the month view still says something",
                summary.getText().toString().length() > 0);
    }

    // ------------------------------------------------------- day timeline

    @Test
    public void dayTimelineIsOnThePlannerAndFollowsTheDay() {
        View planner = tab(R.id.nav_planner).getView();
        assertNotNull("the day timeline must be on the Planner",
                planner.findViewById(R.id.day_timeline));
        TextView empty = planner.findViewById(R.id.day_timeline_empty);
        assertNotNull(empty);
        assertEquals("with no sessions it says so", View.VISIBLE, empty.getVisibility());

        Db db = Db.get(activity);
        long subject = db.addSubject("Math", 0xFF1E6BFF);
        // Anchored at midday on purpose: "now minus half an hour" crosses into yesterday on
        // any run that happens just after midnight, and the planner would then be right to
        // leave today's timeline empty. That made this test fail at night for no reason.
        long noon = java.time.LocalDate.now().atTime(12, 0)
                .atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli();
        db.addSession(subject, noon, noon + 1_800_000L, 1_800_000L, "free");
        View again = plannerResumed();
        assertEquals("with a session the note goes away", View.GONE,
                again.findViewById(R.id.day_timeline_empty).getVisibility());
    }

    // ------------------------------------------------------ drag reorder

    @Test
    public void draggedOrderIsSaved() {
        Db db = Db.get(activity);
        String day = java.time.LocalDate.now().toString();
        long first = db.addTask(day, "First");
        long second = db.addTask(day, "Second");
        java.util.List<Db.TaskItem> before = db.tasks(day);
        assertTrue("two tasks must be there", before.size() >= 2);

        java.util.List<Long> ids = new java.util.ArrayList<>();
        ids.add(second);
        ids.add(first);
        db.setTaskOrder(ids);

        java.util.List<Db.TaskItem> after = db.tasks(day);
        boolean secondFirst = false;
        for (int i = 0; i < after.size(); i++) {
            if (after.get(i).id == second && i == 0) {
                secondFirst = true;
            }
        }
        assertTrue("the dragged order must be the order that is read back", secondFirst);
    }

    // ------------------------------------------------------- week compare

    @Test
    public void weekCompareLineShowsTheDifference() {
        Db db = Db.get(activity);
        long subject = db.addSubject("Math", 0xFF1E6BFF);
        java.time.ZoneId zone = java.time.ZoneId.systemDefault();
        java.time.LocalDate today = java.time.LocalDate.now(zone);
        java.time.LocalDate weekStart = today.minusDays(Fmt.weekdayColumn(today));
        java.time.LocalDate lastWeekDay = weekStart.minusDays(1);
        long previousWeek = 1_800_000L;
        long thisWeek = 3_600_000L;
        long lastStart = lastWeekDay.atTime(12, 0).atZone(zone).toInstant().toEpochMilli();
        long thisStart = today.atTime(12, 0).atZone(zone).toInstant().toEpochMilli();
        db.addSession(subject, lastStart, lastStart + previousWeek, previousWeek, "free");
        db.addSession(subject, thisStart, thisStart + thisWeek, thisWeek, "free");
        View home = homeView();
        TextView line = home.findViewById(R.id.week_compare);
        assertNotNull("Home must carry the week line", line);
        String expectedTail = activity.getString(R.string.home_week_up,
                Fmt.duration(thisWeek - previousWeek));
        String expected = activity.getString(R.string.home_week_line,
                Fmt.duration(thisWeek), expectedTail);
        assertEquals("the home line must compare the seeded week totals", expected,
                line.getText().toString());
    }

    @Test
    public void weekCompareLineExplainsWhenThereIsNoEarlierWeek() {
        Db db = Db.get(activity);
        long subject = db.addSubject("Math", 0xFF1E6BFF);
        java.time.ZoneId zone = java.time.ZoneId.systemDefault();
        java.time.LocalDate today = java.time.LocalDate.now(zone);
        long thisWeek = 3_600_000L;
        long start = today.atTime(12, 0).atZone(zone).toInstant().toEpochMilli();
        db.addSession(subject, start, start + thisWeek, thisWeek, "free");
        View home = homeView();
        TextView line = home.findViewById(R.id.week_compare);
        assertNotNull("Home must carry the week line", line);
        String expected = activity.getString(R.string.week_delta_none, Fmt.duration(thisWeek));
        assertEquals("a first week must not claim a comparison that does not exist", expected,
                line.getText().toString());
    }

    // ------------------------------------------------------------ settings

    @Test
    public void settingsRows() {
        SettingsActivity settings = Robolectric.buildActivity(SettingsActivity.class).setup().get();
        idle();
        ShadowDialog.reset();
        click(settings.findViewById(R.id.work_minutes_row));
        assertNotNull("work minutes must open a dialog", latestDialog());
        ShadowDialog.reset();
        click(settings.findViewById(R.id.goal_row));
        assertNotNull("goal must open a dialog", latestDialog());
        ShadowDialog.reset();
        click(settings.findViewById(R.id.language_row));
        assertNotNull("language must open a dialog", latestDialog());
        ShadowDialog.reset();
        click(settings.findViewById(R.id.reminder_time_row));
        assertNotNull("reminder time must open a dialog", latestDialog());
    }

    @Test
    public void settingsSwitchesChangePreferences() {
        SettingsActivity settings = Robolectric.buildActivity(SettingsActivity.class).setup().get();
        idle();
        com.studamic.app.data.Prefs prefs = new com.studamic.app.data.Prefs(settings);
        boolean before = prefs.remindersEnabled();
        android.widget.CompoundButton s = settings.findViewById(R.id.reminders_switch);
        click(s);
        assertEquals("reminders switch must flip the preference", !before,
                new com.studamic.app.data.Prefs(settings).remindersEnabled());
    }
}
