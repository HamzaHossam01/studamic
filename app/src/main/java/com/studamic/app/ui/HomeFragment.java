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
import com.studamic.app.SettingsActivity;
import com.studamic.app.data.Db;
import com.studamic.app.util.Goals;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;

public class HomeFragment extends Fragment {

    private TextView todayTotal;
    private TextView autoStudy;
    private TextView streakView;
    private TextView sessionsView;
    private TextView goalText;
    private ProgressBar goalBar;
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
    private android.widget.TextView skyTotal;
    private android.widget.ImageButton skyPrev;
    private android.widget.ImageButton skyNext;
    /** The month the card is showing. Home always opens on the current month. */
    private android.widget.TextView weekCompare;
    private java.time.YearMonth skyMonth = java.time.YearMonth.now();
    private TextView levelName;
    private TextView levelPoints;
    private ProgressBar levelBar;
    private TextView shieldsCount;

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
        streakView = root.findViewById(R.id.streak);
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
        skyTotal = root.findViewById(R.id.home_sky_total);
        skyPrev = root.findViewById(R.id.home_sky_prev);
        skyNext = root.findViewById(R.id.home_sky_next);
        skyPrev.setOnClickListener(v -> stepSky(-1));
        skyNext.setOnClickListener(v -> stepSky(1));
        root.findViewById(R.id.home_sky_share).setOnClickListener(v -> shareSky());
        levelName = root.findViewById(R.id.level_name);
        levelPoints = root.findViewById(R.id.level_points);
        levelBar = root.findViewById(R.id.level_bar);
        shieldsCount = root.findViewById(R.id.shields_count);
        dayLine.setOnClickListener(v ->
                startActivity(new Intent(getContext(), com.studamic.app.HistoryActivity.class)));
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
        autoStudy.setTextColor(requireContext().getColor(R.color.text_secondary));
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
        examLine.setTextColor(requireContext().getColor(R.color.text_primary));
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
        skyTotal.setText(total > 0L ? Fmt.withUnit(Fmt.duration(total)) : "");
        if (skyEmpty != null) {
            skyEmpty.setVisibility(total > 0L ? View.GONE : View.VISIBLE);
            skyEmpty.setText(R.string.home_sky_empty);
        }
        java.time.YearMonth now = java.time.YearMonth.now();
        skyNext.setEnabled(skyMonth.isBefore(now));
        skyNext.setAlpha(skyMonth.isBefore(now) ? 1f : 0.3f);
        java.time.ZoneId zone = java.time.ZoneId.systemDefault();
        // the arrow looks at the month it would open, not the one on screen
        long targetEnd = skyMonth.atDay(1).atStartOfDay(zone).toInstant().toEpochMilli();
        boolean earlier = !Db.get(requireContext()).sessionsBetween(0L, targetEnd).isEmpty();
        skyPrev.setEnabled(earlier);
        skyPrev.setAlpha(earlier ? 1f : 0.3f);
    }

    private void stepSky(int months) {
        if (getContext() == null) {
            return;
        }
        java.time.YearMonth target = skyMonth.plusMonths(months);
        if (target.isAfter(java.time.YearMonth.now())) {
            return;
        }
        java.time.ZoneId zone = java.time.ZoneId.systemDefault();
        long targetEnd = target.plusMonths(1).atDay(1).atStartOfDay(zone)
                .toInstant().toEpochMilli();
        if (months < 0 && Db.get(requireContext()).sessionsBetween(0L, targetEnd).isEmpty()) {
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
        todayTotal.setText(Fmt.withUnit(Fmt.duration(total)));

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
        streakView.setText(getString(R.string.home_streak, Fmt.num(
                com.studamic.app.util.Streak.current(db, totals, db.protectedDays()))));
        int shields = com.studamic.app.util.Shields.held(db);
        shieldsCount.setText(getString(R.string.shields_count, Fmt.num(shields)));
        shieldsCount.setVisibility(shields > 0 ? View.VISIBLE : View.GONE);

        int points = db.pointsTotal();
        levelName.setText(getString(com.studamic.app.util.Rewards.tierNameRes(points)));
        levelPoints.setText(getString(R.string.level_points,
                Fmt.num(com.studamic.app.util.Rewards.intoLevel(points)),
                Fmt.num(com.studamic.app.util.Rewards.POINTS_PER_LEVEL)));
        levelBar.setProgress(com.studamic.app.util.Rewards.levelProgressPercent(points));

        List<long[]> spans = new java.util.ArrayList<>();
        for (Db.Session session : sessions) {
            spans.add(new long[]{session.startMs, session.endMs});
        }
        dayLine.setDay(from, spans, System.currentTimeMillis());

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
                            Math.round(Goals.progress(requireContext()) * 100f)));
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
            examCard.setVisibility(View.GONE);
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
