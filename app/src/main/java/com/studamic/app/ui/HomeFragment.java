package com.studamic.app.ui;

import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.studamic.app.MainActivity;
import com.studamic.app.R;
import com.studamic.app.ui.Tok;
import com.studamic.app.SettingsActivity;
import com.studamic.app.data.Db;
import com.studamic.app.util.Goals;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;

public class HomeFragment extends Fragment {

    private TextView todayTotal;
    /** The once-a-second look at the running session, and how many ticks have gone by. */
    private Runnable tick;
    private int ticks;
    private TextView autoStudy;
    private TextView sessionsView;
    private TextView goalText;
    private BarWithTick goalBar;
    private LinearLayout subjectRows;
    private TextView emptyHint;
    private LinearLayout examCard;
    private TextView examLine;
    private LinearLayout planRows;
    private TextView planTodayShare;
    private LinearLayout flashcardsRow;
    private TextView flashcardsDue;
    private DayLineView dayLine;
    private SkyView skyView;
    private android.widget.TextView skyMonthLabel;
    private android.widget.TextView skyEmpty;
    private View skyStar;
    private android.widget.TextView skyTotal;
    private android.view.View skyPrev;
    private android.view.View skyNext;
    /** The month the card is showing. Home always opens on the current month. */
    private android.widget.TextView weekCompare;
    private java.time.YearMonth skyMonth = java.time.YearMonth.now();

    /** How far back the sky's arrows go: two years of months, every one of them reachable. */
    static final int SKY_FLOOR_MONTHS = 24;
    private TextView levelName;
    private StampView levelStamp;
    private TextView levelPoints;
    private BarWithTick levelBar;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        View root = inflater.inflate(R.layout.fragment_home, container, false);
        Ui.padForNavBar(root);
        android.widget.ImageView mark = root.findViewById(R.id.logo_mark);
        android.graphics.Bitmap myPhoto = com.studamic.app.data.Avatar.load(requireContext());
        if (mark != null && myPhoto != null) {
            mark.setImageBitmap(myPhoto);
        }
        todayTotal = root.findViewById(R.id.today_total);
        Faces.apply(root.findViewById(R.id.home_wordmark),
                "ar".equals(com.studamic.app.util.AppLocale.languageTag(
                        com.studamic.app.util.AppLocale.ui())));
        android.widget.TextView headerDate = root.findViewById(R.id.home_header_date);
        if (headerDate != null) {
            headerDate.setText(Fmt.dateShort(java.time.LocalDate.now(java.time.ZoneId.systemDefault())));
        }
        sessionsView = root.findViewById(R.id.sessions_count);
        goalText = root.findViewById(R.id.goal_text);
        goalBar = root.findViewById(R.id.goal_bar);
        subjectRows = root.findViewById(R.id.subject_rows);
        emptyHint = root.findViewById(R.id.home_empty);
        planRows = root.findViewById(R.id.plan_rows);
        planTodayShare = root.findViewById(R.id.plan_today_share);
        dayLine = root.findViewById(R.id.day_line);
        weekCompare = root.findViewById(R.id.week_compare);
        skyMonth = java.time.YearMonth.now();
        skyView = root.findViewById(R.id.home_sky);
        skyMonthLabel = root.findViewById(R.id.home_sky_month);
        skyEmpty = root.findViewById(R.id.home_sky_empty);
        skyStar = root.findViewById(R.id.sky_star);
        skyTotal = root.findViewById(R.id.home_sky_total);
        skyPrev = root.findViewById(R.id.home_sky_prev);
        skyNext = root.findViewById(R.id.home_sky_next);
        // A star is one session: tapping it shows which one it was.
        skyView.setOnStarTap(session -> showStarSession(session));
        skyPrev.setOnClickListener(v -> stepSky(-1));
        skyNext.setOnClickListener(v -> stepSky(1));
        root.findViewById(R.id.home_sky_share).setOnClickListener(v -> shareSky());
        levelName = root.findViewById(R.id.level_name);
        levelPoints = root.findViewById(R.id.level_points);
        levelBar = root.findViewById(R.id.level_bar);
        levelStamp = root.findViewById(R.id.level_stamp);
        dayLine.setOnClickListener(v ->
                startActivity(new Intent(getContext(), com.studamic.app.HistoryActivity.class)));
        // The level line opens the achievements page: it is where everything earned lives, so
        // it should be one tap from the home screen and not a hidden screen.
        root.findViewById(R.id.level_block).setOnClickListener(v ->
                startActivity(new Intent(getContext(),
                        com.studamic.app.AchievementsActivity.class)));
        flashcardsRow = root.findViewById(R.id.flashcards_row);
        flashcardsDue = root.findViewById(R.id.flashcards_due);
        flashcardsRow.setOnClickListener(v ->
                startActivity(new Intent(getContext(), com.studamic.app.ui.FlashcardsActivity.class)));

        root.findViewById(R.id.start_now).setOnClickListener(v -> {
            if (getActivity() instanceof MainActivity) {
                ((MainActivity) getActivity()).openTimerAndStart();
            }
        });
        android.view.ViewGroup parent = (android.view.ViewGroup) todayTotal.getParent();
        autoStudy = new TextView(requireContext());
        autoStudy.setTextColor(Tok.color(R.attr.tok_ink_label));
        autoStudy.setTextSize(12f);
        LinearLayout.LayoutParams autoParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        autoParams.topMargin = Math.round(4 * getResources().getDisplayMetrics().density);
        parent.addView(autoStudy, parent.indexOfChild(todayTotal) + 1, autoParams);
        int cardPad = Math.round(14 * getResources().getDisplayMetrics().density);
        examCard = new LinearLayout(requireContext());
        examCard.setOrientation(LinearLayout.VERTICAL);
        examCard.setBackgroundResource(R.drawable.bg_row);
        examCard.setPadding(cardPad, Math.round(14 * getResources().getDisplayMetrics().density),
                cardPad, Math.round(14 * getResources().getDisplayMetrics().density));
        LinearLayout.LayoutParams cardParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        cardParams.topMargin = cardPad;
        examCard.setLayoutParams(cardParams);
        examLine = new TextView(requireContext());
        examLine.setTextColor(Tok.color(R.attr.tok_ink_primary));
        examLine.setTextSize(13f);
        examCard.addView(examLine);
        examCard.setOnClickListener(v ->
                startActivity(new Intent(getContext(), com.studamic.app.ui.ExamsActivity.class)));
        parent.addView(examCard, 1);

        root.findViewById(R.id.add_subject_plus).setOnClickListener(v -> {
            if (getActivity() instanceof MainActivity) {
                ((MainActivity) getActivity()).openSubjectsAndAdd();
            }
        });
        root.findViewById(R.id.open_settings_gear).setOnClickListener(v ->
                startActivity(new Intent(getContext(), SettingsActivity.class)));
        return root;
    }

    @Override
    public void onResume() {
        super.onResume();
        refresh();
        startTicking();
    }

    @Override
    public void onPause() {
        stopTicking();
        super.onPause();
    }

    /** How long the session that is running right now has lasted, when it began today. */
    private long runningTodayMs(long from, long to) {
        if (getContext() == null) {
            return 0L;
        }
        com.studamic.app.timer.TimerEngine engine =
                com.studamic.app.timer.TimerEngine.get(requireContext());
        if (!engine.isRunning() || !engine.hasSession()) {
            return 0L;
        }
        long elapsed = engine.elapsedMs();
        long startedAt = System.currentTimeMillis() - elapsed;
        return startedAt >= from && startedAt < to ? elapsed : 0L;
    }

    /** A light tick while a session runs, so today's number follows the clock on screen. */
    private void startTicking() {
        stopTicking();
        if (getView() == null) {
            return;
        }
        tick = new Runnable() {
            @Override
            public void run() {
                if (getView() == null || getContext() == null) {
                    return;
                }
                com.studamic.app.timer.TimerEngine engine =
                        com.studamic.app.timer.TimerEngine.get(requireContext());
                boolean running = engine.isRunning() && engine.hasSession();
                if (running) {
                    updateTodayTotal();
                    ticks++;
                    if (ticks % 10 == 0) {
                        refreshSky();
                    }
                }
                getView().postDelayed(this, 1000L);
            }
        };
        getView().postDelayed(tick, 1000L);
    }

    private void stopTicking() {
        if (tick != null && getView() != null) {
            getView().removeCallbacks(tick);
        }
        tick = null;
    }

    /** Just the number under «مذاكرة اليوم», so a tick costs nothing else. */
    private void updateTodayTotal() {
        if (getContext() == null || todayTotal == null) {
            return;
        }
        java.time.ZoneId zone = java.time.ZoneId.systemDefault();
        java.time.LocalDate today = java.time.LocalDate.now();
        long from = today.atStartOfDay(zone).toInstant().toEpochMilli();
        long to = today.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli();
        long total = Db.get(requireContext()).totalBetween(from, to) + runningTodayMs(from, to);
        todayTotal.setText(Fmt.withUnit(Fmt.duration(total)));
    }

    /**
     * The tabs are shown and hidden, not recreated, so a screen that comes back to the front
     * has to read the phone again: a session finished in the timer is already in the numbers.
     */
    @Override
    public void onHiddenChanged(boolean hidden) {
        super.onHiddenChanged(hidden);
        if (!hidden && isAdded() && getContext() != null) {
            refresh();
        }
    }

    /** The month on the card, drawn in place, with the running session filling in live. */
    private void refreshSky() {
        if (skyView == null || getContext() == null) {
            return;
        }
        java.util.List<Db.Session> sessions = sessionsFor(skyMonth);
        skyView.setSessions(sessions);
        com.studamic.app.timer.TimerEngine engine =
                com.studamic.app.timer.TimerEngine.get(getContext());
        boolean currentMonth = skyMonth.equals(java.time.YearMonth.now());
        if (currentMonth && engine.isRunning() && engine.hasSession()) {
            Db.Session live = new Db.Session();
            live.id = -1L;
            live.startMs = System.currentTimeMillis() - engine.elapsedMs();
            live.durationMs = Math.max(60_000L, engine.elapsedMs());
            live.distractionCount = engine.distractionCount();
            skyView.setLiveSession(live);
        } else {
            skyView.setLiveSession(null);
        }
        updateSkyChrome(sessions);
    }

    private java.util.List<Db.Session> sessionsFor(java.time.YearMonth month) {
        java.time.ZoneId zone = java.time.ZoneId.systemDefault();
        long from = month.atDay(1).atStartOfDay(zone).toInstant().toEpochMilli();
        long to = month.plusMonths(1).atDay(1).atStartOfDay(zone).toInstant().toEpochMilli();
        return Db.get(requireContext()).sessionsBetween(from, to);
    }

    /** Month name, that month's total, and arrows that stop at the first session and today. */
    private void updateSkyChrome(java.util.List<Db.Session> sessions) {
        if (skyMonthLabel == null || getContext() == null) {
            return;
        }
        skyMonthLabel.setText(Fmt.monthLabel(skyMonth));
        long total = 0L;
        for (Db.Session session : sessions) {
            total += session.durationMs;
        }
        // the number belongs to a named line: alone beside the month it read as a stray label
        skyTotal.setText(total > 0L
                ? getString(R.string.sky_month_total, Fmt.duration(total)) : "");
        // an empty line still takes a line's height, so a month with nothing in it keeps no gap
        skyTotal.setVisibility(total > 0L ? View.VISIBLE : View.GONE);
        if (skyEmpty != null) {
            // the drawn star is the empty sky; the words only speak when the star cannot
            skyEmpty.setVisibility(View.GONE);
            skyEmpty.setText(R.string.home_sky_empty);
            if (skyStar != null) {
                skyStar.setVisibility(total > 0L ? View.GONE : View.VISIBLE);
            }
        }
        java.time.YearMonth now = java.time.YearMonth.now();
        // The arrows browse months, they do not gate on whether a month happens to hold a
        // session: a month with nothing in it is still a sky you can stand on, and an arrow
        // that dies at the newest empty month reads as broken. They stop at today going
        // forward, and SKY_FLOOR_MONTHS back going the other way.
        boolean canGoForward = skyMonth.isBefore(now);
        skyNext.setEnabled(canGoForward);
        skyNext.setAlpha(canGoForward ? 1f : 0.3f);
        boolean canGoBack = skyMonth.isAfter(now.minusMonths(SKY_FLOOR_MONTHS));
        skyPrev.setEnabled(canGoBack);
        skyPrev.setAlpha(canGoBack ? 1f : 0.3f);
    }

    /** The session behind one star: what was studied, when, and for how long. */
    private void showStarSession(Db.Session session) {
        if (getContext() == null || session == null) {
            return;
        }
        android.content.Context ctx = requireContext();
        java.time.ZonedDateTime start = java.time.Instant.ofEpochMilli(session.startMs)
                .atZone(java.time.ZoneId.systemDefault());
        java.time.ZonedDateTime end = java.time.Instant.ofEpochMilli(session.endMs)
                .atZone(java.time.ZoneId.systemDefault());
        java.util.Locale locale = Fmt.locale();
        String date = Fmt.localizeDigits(start.format(java.time.format.DateTimeFormatter
                .ofPattern("d MMMM yyyy", locale)));
        String clock = getString(R.string.sky_star_range,
                Fmt.localizeDigits(start.format(
                        java.time.format.DateTimeFormatter.ofPattern("HH:mm", locale))),
                Fmt.localizeDigits(end.format(
                        java.time.format.DateTimeFormatter.ofPattern("HH:mm", locale))));
        String subject = session.subjectName == null || session.subjectName.trim().isEmpty()
                ? getString(R.string.sky_star_free) : session.subjectName;

        android.widget.LinearLayout box = new android.widget.LinearLayout(ctx);
        box.setOrientation(android.widget.LinearLayout.VERTICAL);
        int pad = Ui.dp(ctx, 20);
        box.setPadding(pad, Ui.dp(ctx, 8), pad, 0);

        android.widget.TextView name = new android.widget.TextView(ctx);
        name.setText(subject);
        name.setTextSize(17f);
        name.setTypeface(android.graphics.Typeface.DEFAULT, android.graphics.Typeface.BOLD);
        name.setTextColor(Tok.color(R.attr.tok_ink_primary));
        box.addView(name);

        addStarLine(ctx, box, R.string.sky_star_when, date + " · " + clock);
        addStarLine(ctx, box, R.string.sky_star_length, Fmt.duration(session.durationMs));
        if (session.distractionCount == 0) {
            android.widget.TextView clean = new android.widget.TextView(ctx);
            clean.setText(R.string.sky_star_clean);
            clean.setTextSize(12f);
            clean.setTypeface(android.graphics.Typeface.DEFAULT, android.graphics.Typeface.BOLD);
            clean.setTextColor(Tok.color(R.attr.tok_signal_ink));
            clean.setPadding(0, Ui.dp(ctx, 8), 0, 0);
            box.addView(clean);
        }

        new androidx.appcompat.app.AlertDialog.Builder(ctx)
                .setTitle(R.string.sky_star_title)
                .setView(box)
                .setPositiveButton(R.string.ok, null)
                .show();
    }

    private void addStarLine(android.content.Context ctx, android.widget.LinearLayout parent,
                             int labelRes, String value) {
        android.widget.LinearLayout row = new android.widget.LinearLayout(ctx);
        row.setOrientation(android.widget.LinearLayout.HORIZONTAL);
        row.setPadding(0, Ui.dp(ctx, 8), 0, 0);
        android.widget.TextView label = new android.widget.TextView(ctx);
        label.setText(labelRes);
        label.setTextSize(12f);
        label.setTextColor(Tok.color(R.attr.tok_ink_label));
        row.addView(label, new android.widget.LinearLayout.LayoutParams(
                0, android.widget.LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        android.widget.TextView text = new android.widget.TextView(ctx);
        text.setText(value);
        text.setTextSize(13f);
        text.setTextColor(Tok.color(R.attr.tok_ink_primary));
        row.addView(text);
        parent.addView(row);
    }

    private void stepSky(int months) {
        if (getContext() == null) {
            return;
        }
        java.time.YearMonth now = java.time.YearMonth.now();
        java.time.YearMonth target = skyMonth.plusMonths(months);
        if (target.isAfter(now) || target.isBefore(now.minusMonths(SKY_FLOOR_MONTHS))) {
            return;
        }
        skyMonth = target;
        refreshSky();
    }

    /** This week against last week, in hours, so a good week is visible without opening Stats. */
    private void updateWeekCompare(Db db, LocalDate today, ZoneId zone) {
        if (weekCompare == null) {
            return;
        }
        LocalDate thisStart = today.minusDays(Fmt.weekdayColumn(today));
        LocalDate lastStart = thisStart.minusDays(7);
        Map<LocalDate, Long> totals = db.dailyTotals();
        long thisWeek = 0L;
        long lastWeek = 0L;
        for (Map.Entry<LocalDate, Long> e : totals.entrySet()) {
            LocalDate day = e.getKey();
            if (!day.isBefore(thisStart) && day.isBefore(thisStart.plusDays(7))) {
                thisWeek += e.getValue();
            } else if (!day.isBefore(lastStart) && day.isBefore(thisStart)) {
                lastWeek += e.getValue();
            }
        }
        long diff = thisWeek - lastWeek;
        // With no week behind it there is nothing to compare against, so say that instead of
        // claiming he beat a week that does not exist.
        if (lastWeek <= 0L && thisWeek > 0L) {
            weekCompare.setVisibility(View.VISIBLE);
            weekCompare.setText(getString(R.string.week_delta_none, Fmt.duration(thisWeek)));
            return;
        }
        String tail;
        if (diff > 0L) {
            tail = getString(R.string.home_week_up, Fmt.duration(diff));
        } else if (diff < 0L) {
            tail = getString(R.string.home_week_down, Fmt.duration(-diff));
        } else {
            tail = getString(R.string.home_week_same);
        }
        // nothing studied in either week is not a comparison worth a line
        boolean hasWeekData = thisWeek > 0L || lastWeek > 0L;
        weekCompare.setVisibility(hasWeekData ? View.VISIBLE : View.GONE);
        if (hasWeekData) {
            weekCompare.setText(getString(R.string.home_week_line, Fmt.duration(thisWeek), tail));
        }
    }

    private void shareSky() {
        if (getContext() == null) {
            return;
        }
        java.util.List<Db.Session> sessions = sessionsFor(skyMonth);
        int streak = com.studamic.app.util.Streak.current(Db.get(getContext()),
                Db.get(getContext()).dailyTotals(), Db.get(getContext()).protectedDays());
        SkyCard.share(requireActivity(), sessions, skyMonth, streak);
    }

    private void refresh() {
        refreshSky();
        if (getContext() == null) {
            return;
        }
        Db db = Db.get(getContext());
        ZoneId zone = ZoneId.systemDefault();
        LocalDate today = LocalDate.now();
        long from = today.atStartOfDay(zone).toInstant().toEpochMilli();
        long to = today.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli();

        long total = db.totalBetween(from, to);
        // The session running right now is not in the database yet, so it is added here: the
        // number on the home screen moves while he studies, not only after he finishes.
        long running = runningTodayMs(from, to);
        todayTotal.setText(Fmt.withUnit(Fmt.duration(total + running)));

        int autoMinutes = com.studamic.app.focus.StudyWatch.todayMinutes(requireContext());
        if (autoStudy != null) {
            if (autoMinutes > 0) {
                autoStudy.setVisibility(View.VISIBLE);
                autoStudy.setText(getString(R.string.home_auto_study, Fmt.num(autoMinutes)));
            } else {
                autoStudy.setVisibility(View.GONE);
            }
        }

        List<Db.Session> sessions = db.sessionsBetween(from, to);
        sessionsView.setText(sessions.isEmpty()
                ? getString(R.string.home_sessions_none)
                : getString(R.string.home_sessions_count, Fmt.num(sessions.size())));

        Map<LocalDate, Long> totals = db.dailyTotals();
        com.studamic.app.util.Shields.reconcile(db, totals);
        // the streak lives in the footer bar now, so the page does not repeat it
        int shields = com.studamic.app.util.Shields.held(db);

        int points = db.pointsTotal();
        levelName.setText(getString(com.studamic.app.util.Rewards.tierNameRes(points)));
        if (levelStamp != null) {
            levelStamp.setWord(levelName.getText());
        }
        levelPoints.setText(getString(R.string.level_points,
                Fmt.num(com.studamic.app.util.Rewards.intoLevel(points)),
                Fmt.num(com.studamic.app.util.Rewards.POINTS_PER_LEVEL)));
        levelBar.setProgress(com.studamic.app.util.Rewards.levelProgressPercent(points));

        List<long[]> spans = new java.util.ArrayList<>();
        for (Db.Session session : sessions) {
            spans.add(new long[]{session.startMs, session.endMs});
        }
        dayLine.setDay(from, spans, System.currentTimeMillis());
        // an empty timeline says nothing, so it steps out instead of drawing a bare rule
        boolean hasTimeline = !spans.isEmpty();
        dayLine.setVisibility(hasTimeline ? View.VISIBLE : View.GONE);
        View caption = getView() == null ? null : getView().findViewById(R.id.day_line_caption);
        if (caption != null) {
            caption.setVisibility(hasTimeline ? View.VISIBLE : View.GONE);
        }

        long goal = Goals.goalMs(requireContext());
        if (goal <= 0L) {
            goalText.setVisibility(View.GONE);
            goalBar.setVisibility(View.GONE);
        } else {
            goalText.setVisibility(View.VISIBLE);
            goalBar.setVisibility(View.VISIBLE);
            goalText.setText(Goals.reached(requireContext())
                    ? getString(R.string.home_goal_done)
                    : getString(R.string.home_goal_line, Fmt.duration(goal),
                            Fmt.ltr(Fmt.num(Math.round(
                                    Goals.progress(requireContext()) * 100f)) + "%")));
            goalBar.setProgress(Math.round(Goals.progress(requireContext()) * 100f));
        }

        updateWeekCompare(db, today, zone);

        Db.Exam nextExam = null;
        for (Db.Exam exam : db.exams()) {
            if (exam.dateMs >= from) {
                nextExam = exam;
                break;
            }
        }
        if (nextExam == null) {
            // This card is the only way into the exams screen, so it stays on the home
            // screen with nothing in it: hiding it made the whole feature unreachable on a
            // fresh install, where there is no exam to show yet.
            examCard.setVisibility(View.VISIBLE);
            examLine.setText(R.string.exam_none);
        } else {
            examCard.setVisibility(View.VISIBLE);
            long days = Math.max(0L, java.time.temporal.ChronoUnit.DAYS.between(
                    LocalDate.now(),
                    java.time.Instant.ofEpochMilli(nextExam.dateMs).atZone(zone).toLocalDate()));
            examLine.setText(getString(R.string.home_exam_line, nextExam.subjectName, Fmt.num(days)));
        }

        PlanView.bind(requireContext(), planRows, db);
        long share = PlanView.dailyShareTotalMs(requireContext(), db);
        if (share > 0L) {
            planTodayShare.setText(getString(R.string.plan_today,
                    Fmt.duration(Goals.todayMs(requireContext())), Fmt.duration(share)));
        } else {
            planTodayShare.setText("");
        }
        int due = db.dueCards(-1L);
        flashcardsDue.setText(Fmt.num(due));
        flashcardsRow.setVisibility(due > 0 || !db.cards(-1L).isEmpty() ? View.VISIBLE : View.GONE);

        subjectRows.removeAllViews();
        Map<String, Long> per = db.perSubjectOnDay(today);
        if (per.isEmpty()) {
            emptyHint.setVisibility(View.VISIBLE);
        } else {
            emptyHint.setVisibility(View.GONE);
            LayoutInflater inflater = LayoutInflater.from(getContext());
            for (Map.Entry<String, Long> e : per.entrySet()) {
                View row = inflater.inflate(R.layout.item_subject_stat, subjectRows, false);
                TextView name = row.findViewById(R.id.row_name);
                TextView value = row.findViewById(R.id.row_value);
                name.setText(e.getKey());
                value.setText(Fmt.duration(e.getValue()));
                subjectRows.addView(row);
            }
        }
    }

    private int streak(Map<LocalDate, Long> totals) {
        return com.studamic.app.util.Streak.current(Db.get(requireContext()), totals,
                Db.get(requireContext()).protectedDays());
    }
}
