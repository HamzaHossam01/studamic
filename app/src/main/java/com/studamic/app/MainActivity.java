package com.studamic.app;

import com.studamic.app.ui.Tok;
import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentManager;
import androidx.fragment.app.FragmentTransaction;

import com.studamic.app.ui.TabBar;
import com.studamic.app.data.Prefs;
import com.studamic.app.ui.HomeFragment;
import com.studamic.app.ui.PlannerFragment;
import com.studamic.app.ui.StatsFragment;
import com.studamic.app.ui.SubjectsFragment;
import com.studamic.app.ui.TimerFragment;
import com.studamic.app.util.Notifications;

public class MainActivity extends com.studamic.app.ui.StudamicActivity {

    private com.studamic.app.ui.StreakFooter streakFooter;

    @Override
    protected void attachBaseContext(android.content.Context base) {
        super.attachBaseContext(com.studamic.app.util.AppLocale.wrap(base));
    }

    public static final String EXTRA_START_TIMER = "start_timer";

    private TabBar nav;
    private String appliedOrder = "";
    /** The profile sheet is asked at most once per run of the app. */
    private boolean profileSheetShown;

    /** Long-press shortcuts land here: which screen, or which session to start. */
    public static final String EXTRA_SHORTCUT = "shortcut";
    /** Notification action: land on the Timer with the subject chooser open. */
    public static final String EXTRA_PICK_SUBJECT = "pick_subject";

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        handleShortcut(intent);
    }

    private void handleShortcut(Intent intent) {
        if (intent == null) {
            return;
        }
        if (intent.getBooleanExtra(EXTRA_PICK_SUBJECT, false)) {
            intent.removeExtra(EXTRA_PICK_SUBJECT);
            intent.removeExtra(EXTRA_SHORTCUT);
            nav.setSelectedItemId(R.id.nav_timer);
            Fragment picker = getSupportFragmentManager().findFragmentByTag("timer");
            if (picker instanceof TimerFragment) {
                ((TimerFragment) picker).pickSubjectNow();
            }
            return;
        }
        String which = intent.getStringExtra(EXTRA_SHORTCUT);
        if (which == null) {
            return;
        }
        intent.removeExtra(EXTRA_SHORTCUT);
        if ("start_focus".equals(which)) {
            openTimerAndStart();
        } else if ("start_free".equals(which)) {
            openTimerAndStartFree();
        } else if ("timer".equals(which)) {
            nav.setSelectedItemId(R.id.nav_timer);
        } else if ("stats".equals(which)) {
            nav.setSelectedItemId(R.id.nav_stats);
        } else if ("planner".equals(which)) {
            nav.setSelectedItemId(R.id.nav_planner);
        }
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);
        streakFooter = findViewById(R.id.streak_footer);
        // Filled before the first frame, so the strip never grows under a finger already down.
        streakFooter.refresh();
        Notifications.ensureChannels(this);

        nav = findViewById(R.id.bottom_nav);
        // The whole window keeps clear of the system bars, on every side: in landscape the bar
        // sits along one edge, and nothing of the app may end up underneath it.
        android.view.View root = findViewById(android.R.id.content);
        androidx.core.view.ViewCompat.setOnApplyWindowInsetsListener(root, (view, insets) -> {
            androidx.core.graphics.Insets bars = insets.getInsets(
                    androidx.core.view.WindowInsetsCompat.Type.systemBars());
            view.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            return insets;
        });
        nav.post(() -> {
            com.studamic.app.ui.Ui.setNavBarHeight(nav.getHeight());
            // fragments may have measured before the bar existed; let them re-apply the inset
            androidx.core.view.ViewCompat.requestApplyInsets(findViewById(R.id.container));
        });
        appliedOrder = new Prefs(this).tabOrder();
        nav.setTabs(specFor(appliedOrder));
        nav.setOnTabSelected(this::showTab);

        if (savedInstanceState == null) {
            nav.setSelectedItemId(R.id.nav_home);
        }
        askNotificationPermission();
        restoreRunningTimer();


        Prefs prefs = new Prefs(this);
        // The account comes first on a fresh install; the permissions cards follow it.
        if (!prefs.accountSetupDone()) {
            startActivity(new Intent(this, com.studamic.app.ui.AccountActivity.class));
        } else if (!prefs.onboardingDone()) {
            startActivity(new Intent(this, com.studamic.app.ui.OnboardingActivity.class));
        }
        // after the first layout, so the screen a shortcut opens is really built
        final Intent firstIntent = getIntent();
        nav.post(() -> handleShortcut(firstIntent));
        if (getIntent() != null && getIntent().getBooleanExtra(EXTRA_START_TIMER, false)) {
            openTimerAndStart();
            getIntent().removeExtra(EXTRA_START_TIMER);
        }
    
        // Invitations waiting for this account are shown once, and any answered today pay out.
        com.studamic.app.cloud.NudgeSync.onAppOpen(this);
}

    /** If the process was killed while a session was running, bring the foreground service back. */
    private void restoreRunningTimer() {
        com.studamic.app.timer.TimerEngine engine =
                com.studamic.app.timer.TimerEngine.get(this);
        if (engine.isRunning()) {
            com.studamic.app.timer.TimerService.startService(this);
        }
    }

    private void askNotificationPermission() {
        if (Build.VERSION.SDK_INT >= 33) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                    != PackageManager.PERMISSION_GRANTED) {
                ActivityCompat.requestPermissions(this,
                        new String[]{Manifest.permission.POST_NOTIFICATIONS}, 12);
            }
        }
    }

    private String tagFor(int itemId) {
        if (itemId == R.id.nav_timer) {
            return "timer";
        }
        if (itemId == R.id.nav_subjects) {
            return "subjects";
        }
        if (itemId == R.id.nav_planner) {
            return "planner";
        }
        if (itemId == R.id.nav_groups) {
            return "groups";
        }
        if (itemId == R.id.nav_stats) {
            return "stats";
        }
        return "home";
    }

    private Fragment create(String tag) {
        if ("timer".equals(tag)) {
            return new TimerFragment();
        }
        if ("subjects".equals(tag)) {
            return new SubjectsFragment();
        }
        if ("planner".equals(tag)) {
            return new PlannerFragment();
        }
        if ("groups".equals(tag)) {
            return new com.studamic.app.ui.GroupsFragment();
        }
        if ("stats".equals(tag)) {
            return new StatsFragment();
        }
        return new HomeFragment();
    }

    private void showTab(int itemId) {
        // the streak belongs to Home: on every other screen it would sit on top of the work
        boolean onHome = itemId == R.id.nav_home;
        View streak = findViewById(R.id.streak_footer);
        if (streak != null) {
            streak.setVisibility(onHome ? View.VISIBLE : View.GONE);
        }
        View streakRule = findViewById(R.id.streak_rule);
        if (streakRule != null) {
            streakRule.setVisibility(onHome ? View.VISIBLE : View.GONE);
        }
        // the content ends where the bar begins, so the last row of Home can be scrolled to
        final View container = findViewById(R.id.container);
        if (container != null) {
            container.setPadding(0, 0, 0, 0);
            if (onHome && streak != null) {
                streak.post(() -> container.setPadding(0, 0, 0, streak.getHeight()));
            }
        }
        String tag = tagFor(itemId);
        FragmentManager fm = getSupportFragmentManager();
        FragmentTransaction tx = fm.beginTransaction();
        for (Fragment f : fm.getFragments()) {
            if (f.isAdded() && !tag.equals(f.getTag())) {
                tx.hide(f);
            }
        }
        try {
            Fragment target = fm.findFragmentByTag(tag);
            if (target == null) {
                target = create(tag);
                tx.add(R.id.container, target, tag);
            } else {
                tx.show(target);
            }
            tx.commitNow();
        } catch (Throwable failure) {
            // One broken screen must not close the app: say so in place and stay open.
            com.studamic.app.util.CrashLog.record(this, failure);
            showScreenFailure();
        }
    }

    private void showScreenFailure() {
        android.widget.FrameLayout container = findViewById(R.id.container);
        if (container == null) {
            return;
        }
        container.removeAllViews();
        android.widget.TextView message = new android.widget.TextView(this);
        message.setText(R.string.crash_body);
        message.setTextColor(Tok.color(R.attr.tok_ink_label));
        int pad = Math.round(24 * getResources().getDisplayMetrics().density);
        message.setPadding(pad, pad, pad, pad);
        container.addView(message);
    }

    /** Used by the home screen: jump to the timer tab and start with the last subject. */
    public void openTimerAndStart() {
        nav.setSelectedItemId(R.id.nav_timer);
        Fragment f = getSupportFragmentManager().findFragmentByTag("timer");
        if (f instanceof TimerFragment) {
            ((TimerFragment) f).startNow();
        }
    }

    /** Shortcut: a free session, no subject and no intention screen. */
    public void openTimerAndStartFree() {
        nav.setSelectedItemId(R.id.nav_timer);
        Fragment f = getSupportFragmentManager().findFragmentByTag("timer");
        if (f instanceof TimerFragment) {
            ((TimerFragment) f).startFreeNow();
        }
    }

    public void openTimerTab() {
        nav.setSelectedItemId(R.id.nav_timer);
    }

    /** Planner row tap: open the timer with that task attached. */
    public void openTimerForTask(long taskId) {
        nav.setSelectedItemId(R.id.nav_timer);
        Fragment f = getSupportFragmentManager().findFragmentByTag("timer");
        if (f instanceof TimerFragment) {
            ((TimerFragment) f).startForTask(taskId);
        }
    }

    /** Used when the person needs the account: the groups tab is where signing in lives. */
    public void openGroupsTab() {
        nav.setSelectedItemId(R.id.nav_groups);
    }

    public void openSubjectsTab() {
        nav.setSelectedItemId(R.id.nav_subjects);
    }

    /** Used by the plus on the home screen: go to subjects and open the add dialog. */
    public void openSubjectsAndAdd() {
        nav.setSelectedItemId(R.id.nav_subjects);
        Fragment f = getSupportFragmentManager().findFragmentByTag("subjects");
        if (f instanceof SubjectsFragment) {
            ((SubjectsFragment) f).addSubject();
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (streakFooter != null) {
            streakFooter.refresh();
        }
        applySavedTabOrder();
        maybeOfferCalendar();
        // The sheet waits for the window to be ready: shown from onResume it could appear before
        // the first frame took focus, and the first taps on it went nowhere.
        android.view.View decor = getWindow() == null ? null : getWindow().getDecorView();
        if (decor != null) {
            decor.postDelayed(this::maybeAskProfile, 350L);
        } else {
            maybeAskProfile();
        }
        com.studamic.app.drive.DriveSync.checkRestore(this);
        com.studamic.app.drive.DriveSync.maybeBackup(this);
        com.studamic.app.drive.DriveSync.explainOnce(this);
        com.studamic.app.update.Updater.checkQuietly(this);
        com.studamic.app.update.Updater.resumePending(this);
        // a week without a look: one gentle prompt, never during a session
        com.studamic.app.update.UpdateNudge.prompt(this);
        if (System.currentTimeMillis() - new Prefs(this).lastProfilePush() > 15L * 60L * 1000L) {
            com.studamic.app.cloud.Cloud.pushProfile(this);
        }
    }

    /** The bar is rebuilt when the order changed in Settings, keeping the open tab open. */
    private void applySavedTabOrder() {
        if (nav == null) {
            return;
        }
        String order = new Prefs(this).tabOrder();
        if (order.equals(appliedOrder)) {
            return;
        }
        appliedOrder = order;
        int open = nav.getSelectedItemId();
        nav.setTabs(specFor(order));
        if (open != View.NO_ID) {
            nav.setSelectedItemId(open);
        }
    }

    private int[][] specFor(String order) {
        java.util.List<String> keys = com.studamic.app.ui.TabOrder.keys(order);
        int[][] spec = new int[keys.size()][];
        for (int i = 0; i < keys.size(); i++) {
            String key = keys.get(i);
            spec[i] = new int[]{com.studamic.app.ui.TabOrder.idFor(key),
                    com.studamic.app.ui.TabOrder.iconFor(key),
                    com.studamic.app.ui.TabOrder.labelFor(key)};
        }
        return spec;
    }

    /** Reads today's calendar and offers (never starts) a timer for a matching event. */
    private void maybeOfferCalendar() {
        if (!com.studamic.app.util.Perms.calendar(this)) {
            return;
        }
        final com.studamic.app.timer.TimerEngine engine = com.studamic.app.timer.TimerEngine.get(this);
        if (engine.isRunning()) {
            return;
        }
        long now = System.currentTimeMillis();
        long to = now + 20 * 60 * 1000L;
        android.database.Cursor cursor = null;
        try {
            android.net.Uri uri = android.provider.CalendarContract.Instances.CONTENT_URI.buildUpon()
                    .appendPath(String.valueOf(now))
                    .appendPath(String.valueOf(to))
                    .build();
            cursor = getContentResolver().query(uri, new String[]{
                    android.provider.CalendarContract.Instances._ID,
                    android.provider.CalendarContract.Instances.TITLE,
                    android.provider.CalendarContract.Instances.BEGIN
            }, null, null, android.provider.CalendarContract.Instances.BEGIN + " ASC");
            if (cursor == null) {
                return;
            }
            java.util.List<com.studamic.app.data.Db.Subject> subjects =
                    com.studamic.app.data.Db.get(this).subjects();
            while (cursor.moveToNext()) {
                long eventId = cursor.getLong(0);
                String title = cursor.getString(1);
                long begin = cursor.getLong(2);
                if (title == null || subjects.isEmpty()) {
                    continue;
                }
                com.studamic.app.data.Db.Subject match = null;
                for (com.studamic.app.data.Db.Subject subject : subjects) {
                    if (title.toLowerCase().contains(subject.name.toLowerCase())) {
                        match = subject;
                        break;
                    }
                }
                if (match == null) {
                    continue;
                }
                Prefs prefs = new Prefs(this);
                if (prefs.calendarOfferedEvent() == eventId) {
                    return;
                }
                prefs.setCalendarOfferedEvent(eventId);
                final com.studamic.app.data.Db.Subject chosen = match;
                new androidx.appcompat.app.AlertDialog.Builder(this)
                        .setTitle(R.string.onboarding_cal_title)
                        .setMessage(getString(R.string.cal_offer, title,
                                com.studamic.app.ui.Fmt.time(begin), chosen.name))
                        .setPositiveButton(R.string.cal_start, (d, w) -> {
                            engine.start(this, chosen.id, chosen.name,
                                    com.studamic.app.timer.TimerEngine.MODE_FREE, "");
                            openTimerTab();
                        })
                        .setNegativeButton(R.string.cal_later, null)
                        .show();
                return;
            }
        } catch (Exception ignored) {
            // calendar unavailable or permission revoked mid-flight: stay silent
        } finally {
            if (cursor != null) {
                cursor.close();
            }
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions,
                                           @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
    }

    /**
     * First launch only: his name and student type, skippable and never in the way. Asked on
     * resume so it lands after onboarding has finished, never behind it.
     */
    private void maybeAskProfile() {
        if (profileSheetShown || isFinishing() || isDestroyed()) {
            return;
        }
        final Prefs prefs = new Prefs(this);
        if (prefs.profileAsked() || !prefs.onboardingDone()) {
            return;
        }
        profileSheetShown = true;
        com.studamic.app.ui.ProfileSheet.show(this);
    }
}
