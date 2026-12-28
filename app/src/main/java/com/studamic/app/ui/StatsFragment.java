package com.studamic.app.ui;

import android.app.AlertDialog;
import android.os.Bundle;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.studamic.app.R;
import com.studamic.app.ui.Tok;
import com.studamic.app.data.Db;

import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class StatsFragment extends Fragment {

    private TextView todayValue;
    private TextView weekValue;
    private TextView monthValue;
    private com.studamic.app.ui.TrendView trendChart;
    private TextView trendSummary;
    private boolean trendByMonth = false;
    private TextView monthLabel;
    private TextView bestHourValue;
    private TextView avgSessionValue;
    private TextView longestStreakValue;
    private TextView sessionCountValue;
    private TextView distractionLine;
    private BarChartView barChart;
    private HeatmapView heatmap;
    private TextView last7Label;
    private com.google.android.material.button.MaterialButton trendWeeks;
    private com.google.android.material.button.MaterialButton trendMonths;
    /** The day picked in the calendar, or null while the seven day view is showing. */
    private LocalDate pickedDay;
    private LinearLayout breakdown;
    private TextView breakdownTitle;

    private final androidx.activity.result.ActivityResultLauncher<String> shareCard =
            registerForActivityResult(
                    new androidx.activity.result.contract.ActivityResultContracts.CreateDocument("image/png"),
                    uri -> {
                        if (uri != null) {
                            writeCard(uri);
                        }
                    });

    private String period = "month";
    /** The month the calendar shows. The label and the grid both read this one value. */
    private YearMonth shownMonth = YearMonth.now();

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        View root = inflater.inflate(R.layout.fragment_stats, container, false);
        Ui.padForNavBar(root);
        Ui.styleSegments(root.findViewById(R.id.period_group));
        todayValue = root.findViewById(R.id.today_value);
        weekValue = root.findViewById(R.id.week_value);
        monthValue = root.findViewById(R.id.month_value);
        trendChart = root.findViewById(R.id.trend_chart);
        trendSummary = root.findViewById(R.id.trend_summary);
        Ui.styleSegments(root.findViewById(R.id.trend_group));
        trendWeeks = root.findViewById(R.id.trend_weeks);
        trendMonths = root.findViewById(R.id.trend_months);
        root.findViewById(R.id.trend_weeks).setOnClickListener(v -> {
            trendByMonth = false;
            refreshTrend();
        });
        root.findViewById(R.id.trend_months).setOnClickListener(v -> {
            trendByMonth = true;
            refreshTrend();
        });
        monthLabel = root.findViewById(R.id.month_label);
        bestHourValue = root.findViewById(R.id.best_hour_value);
        avgSessionValue = root.findViewById(R.id.avg_session_value);
        longestStreakValue = root.findViewById(R.id.longest_streak_value);
        sessionCountValue = root.findViewById(R.id.session_count_value);
        distractionLine = root.findViewById(R.id.distraction_line);
        distractionLine = root.findViewById(R.id.distraction_line);
        barChart = root.findViewById(R.id.bar_chart);
        heatmap = root.findViewById(R.id.heatmap);
        last7Label = root.findViewById(R.id.last7_label);
        breakdown = root.findViewById(R.id.breakdown_container);
        breakdownTitle = root.findViewById(R.id.breakdown_title);

        root.findViewById(R.id.stats_gear).setOnClickListener(v ->
                startActivity(new android.content.Intent(getContext(),
                        com.studamic.app.SettingsActivity.class)));
        ((com.google.android.material.button.MaterialButtonToggleGroup)
                root.findViewById(R.id.period_group)).check(R.id.period_month);
        barChart.setColors(Tok.color(R.attr.tok_signal), Tok.color(R.attr.tok_ink_tertiary));

        root.findViewById(R.id.period_today).setOnClickListener(v -> {
            period = "today";
            refreshBreakdown();
        });
        root.findViewById(R.id.period_week).setOnClickListener(v -> {
            period = "week";
            refreshBreakdown();
        });
        root.findViewById(R.id.period_month).setOnClickListener(v -> {
            period = "month";
            refreshBreakdown();
        });
        root.findViewById(R.id.month_prev).setOnClickListener(v -> {
            shownMonth = shownMonth.minusMonths(1);
            pickedDay = null;
            refreshHeatmap();
        refreshTrend();
        });
        root.findViewById(R.id.month_next).setOnClickListener(v -> {
            shownMonth = shownMonth.plusMonths(1);
            pickedDay = null;
            refreshHeatmap();
        refreshTrend();
        });

        root.findViewById(R.id.open_history).setOnClickListener(v ->
                startActivity(new android.content.Intent(getContext(),
                        com.studamic.app.HistoryActivity.class)));

        heatmap.setOnDayClick(this::pickDay);

        com.studamic.app.ui.AppButton yearButton =
                Ui.secondary(requireContext(), R.string.year_open, 0);
        yearButton.setOnClickListener(v -> startActivity(new android.content.Intent(getContext(),
                com.studamic.app.ui.YearHeatmapActivity.class)));
        android.widget.LinearLayout historyParent =
                root.findViewById(R.id.stats_actions);
        historyParent.addView(yearButton, actionParams(root));

        com.studamic.app.ui.AppButton cardButton =
                Ui.secondary(requireContext(), R.string.share_make, R.drawable.ic_share);
        cardButton.setOnClickListener(v -> shareCard.launch("studamic-card.png"));
        historyParent.addView(cardButton, actionParams(root));
        return root;
    }

    @Override
    public void onResume() {
        super.onResume();
        refreshBadges();
        refreshAll();
    }

    @Override
    public void onHiddenChanged(boolean hidden) {
        super.onHiddenChanged(hidden);
        if (!hidden && isAdded() && getContext() != null) {
            refreshBadges();
            refreshAll();
        }
    }

    private void refreshAll() {
        if (getContext() == null) {
            return;
        }
        Db db = Db.get(getContext());
        ZoneId zone = ZoneId.systemDefault();
        LocalDate today = LocalDate.now();

        long todayStart = today.atStartOfDay(zone).toInstant().toEpochMilli();
        long tomorrowStart = today.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli();

        // The three cards under the chart follow the day picked in the calendar: its own day,
        // the week it falls in and the month it falls in. With no day picked they read today,
        // this week and this month.
        long[] window = StatsWindows.forDay(pickedDay == null ? today : pickedDay, zone);
        todayValue.setText(Fmt.duration(db.totalBetween(window[0], window[1])));
        weekValue.setText(Fmt.duration(db.totalBetween(window[2], window[3])));
        monthValue.setText(Fmt.duration(db.totalBetween(window[4], window[5])));

        if (pickedDay != null) {
            // one day, hour by hour: the calendar is the control and the heading names the day
            long from = pickedDay.atStartOfDay(zone).toInstant().toEpochMilli();
            long to = pickedDay.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli();
            float[] hours = new float[24];
            String[] hourLabels = StatsWindows.hourLabels();
            for (Db.Session session : db.sessionsBetween(from, to)) {
                long at = Math.max(from, Math.min(to, session.startMs));
                int hour = (int) ((at - from) / 3_600_000L);
                hour = Math.max(0, Math.min(23, hour));
                hours[hour] += session.durationMs / 3_600_000f;
            }
            barChart.setData(hours, hourLabels);
            boolean emptyDay = true;
            for (float hour : hours) {
                if (hour > 0f) {
                    emptyDay = false;
                }
            }
            if (last7Label != null) {
                // the heading names the day and says how to get back, so the state is never a trap
                last7Label.setText(Fmt.dayLongYear(pickedDay) + " · "
                        + getString(emptyDay ? R.string.stats_day_empty : R.string.stats_day_back));
            }
        } else {
            float[] values = new float[7];
            String[] labels = new String[7];
            for (int i = 0; i < 7; i++) {
                LocalDate d = today.minusDays(6 - i);
                long from = d.atStartOfDay(zone).toInstant().toEpochMilli();
                long to = d.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli();
                values[i] = db.totalBetween(from, to) / 3600000f;
                labels[i] = Fmt.weekdayHeaders()[Fmt.weekdayColumn(d)];
            }
            barChart.setData(values, labels);
            if (last7Label != null) {
                last7Label.setText(R.string.stats_last7);
            }
        }

        refreshDeepStats(db);
        refreshTodayExtras(db, todayStart, tomorrowStart);
        refreshBreakdown();
        refreshHeatmap();
        refreshTrend();
        applyEmptyState(db.sessionCount() == 0);
    }

    /**
     * With nothing recorded yet the charts have nothing to say, so the screen shows one short
     * message instead of empty grids, a flat trend line and a challenge nobody has started.
     */
    private void applyEmptyState(boolean empty) {
        if (getView() == null) {
            return;
        }
        int[] always = {R.id.last7_label, R.id.bar_chart, R.id.heatmap, R.id.week_plan_label,
                R.id.plan_stats_rows, R.id.week_delta_line, R.id.trend_title_label,
                R.id.trend_group, R.id.trend_chart, R.id.trend_summary,
                R.id.breakdown_title, R.id.period_group, R.id.breakdown_container};
        for (int id : always) {
            android.view.View v = getView().findViewById(id);
            if (v != null) {
                v.setVisibility(empty ? android.view.View.GONE : android.view.View.VISIBLE);
            }
        }
        if (empty) {
            int[] extras = {R.id.challenge_line, R.id.season_line, R.id.distraction_line};
            for (int id : extras) {
                android.view.View v = getView().findViewById(id);
                if (v != null) {
                    v.setVisibility(android.view.View.GONE);
                }
            }
        }
        android.view.View card = getView().findViewById(R.id.stats_empty);
        if (card != null) {
            card.setVisibility(empty ? android.view.View.VISIBLE : android.view.View.GONE);
        }
    }

    private void refreshDeepStats(Db db) {
        List<Db.Session> all = db.allSessions();
        Map<Integer, Long> perHour = new HashMap<>();
        long total = 0L;
        for (Db.Session s : all) {
            int hour = java.time.Instant.ofEpochMilli(s.startMs)
                    .atZone(ZoneId.systemDefault()).getHour();
            Long prev = perHour.get(hour);
            perHour.put(hour, (prev == null ? 0L : prev) + s.durationMs);
            total += s.durationMs;
        }
        int bestHour = -1;
        long bestTotal = 0L;
        for (Map.Entry<Integer, Long> e : perHour.entrySet()) {
            if (e.getValue() > bestTotal) {
                bestTotal = e.getValue();
                bestHour = e.getKey();
            }
        }
        bestHourValue.setText(bestHour < 0 ? "—" : Fmt.hourRange(bestHour));
        avgSessionValue.setText(all.isEmpty() ? "—" : Fmt.duration(total / all.size()));
        sessionCountValue.setText(Fmt.num(db.sessionCount()));
        longestStreakValue.setText(Fmt.num(longestStreak(db.dailyTotals())));
    }

    private int currentStreak() {
        // Same rule as the home screen, so shield-protected days count here too.
        com.studamic.app.data.Db db = Db.get(requireContext());
        return com.studamic.app.util.Streak.current(db, db.dailyTotals(), db.protectedDays());
    }

    private void writeCard(android.net.Uri uri) {
        try {
            android.graphics.Bitmap bmp = renderCard();
            java.io.OutputStream out = requireContext().getContentResolver().openOutputStream(uri);
            if (out == null) {
                throw new IllegalStateException("no stream");
            }
            bmp.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, out);
            out.close();
            android.widget.Toast.makeText(requireContext(), R.string.share_saved,
                    android.widget.Toast.LENGTH_SHORT).show();
        } catch (Exception e) {
            android.widget.Toast.makeText(requireContext(), R.string.share_failed,
                    android.widget.Toast.LENGTH_SHORT).show();
        }
    }

    /** A plain PNG of today: hours, streak, top subjects. No network, no external fonts. */
    private android.graphics.Bitmap renderCard() {
        int w = 1080;
        int h = 1350;
        android.graphics.Bitmap bmp = android.graphics.Bitmap.createBitmap(w, h,
                android.graphics.Bitmap.Config.ARGB_8888);
        android.graphics.Canvas canvas = new android.graphics.Canvas(bmp);
        canvas.drawColor(Tok.color(R.attr.tok_surface));

        android.graphics.Paint paint = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
        boolean rtlCard = getResources().getConfiguration().getLayoutDirection()
                == android.view.View.LAYOUT_DIRECTION_RTL;
        paint.setTextAlign(rtlCard ? android.graphics.Paint.Align.RIGHT
                : android.graphics.Paint.Align.LEFT);
        float textX = rtlCard ? w - 72 : 72;
        paint.setColor(Tok.color(R.attr.tok_signal));
        canvas.drawRect(0, 0, w, 20, paint);

        paint.setColor(Tok.color(R.attr.tok_ink_label));
        paint.setTextSize(42f);
        paint.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        canvas.drawText(getString(R.string.widget_title), textX, 150, paint);

        paint.setColor(Tok.color(R.attr.tok_ink_primary));
        paint.setTextSize(130f);
        canvas.drawText(Fmt.duration(com.studamic.app.util.Goals.todayMs(requireContext())), textX, 320, paint);

        paint.setColor(Tok.color(R.attr.tok_ink_label));
        paint.setTextSize(38f);
        paint.setTypeface(android.graphics.Typeface.DEFAULT);
        canvas.drawText(getString(R.string.share_hours_label), textX, 380, paint);

        paint.setColor(Tok.color(R.attr.tok_signal_ink));
        paint.setTextSize(46f);
        paint.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        canvas.drawText(getString(R.string.share_streak, Fmt.num(currentStreak())), textX, 470, paint);

        paint.setTypeface(android.graphics.Typeface.DEFAULT);
        paint.setTextSize(40f);
        paint.setColor(Tok.color(R.attr.tok_ink_primary));
        int y = 580;
        ZoneId zone = ZoneId.systemDefault();
        LocalDate today = LocalDate.now();
        long from = today.atStartOfDay(zone).toInstant().toEpochMilli();
        long to = today.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli();
        for (Map.Entry<String, Long> e : Db.get(requireContext()).perSubjectBetween(from, to).entrySet()) {
            if (y > h - 160) {
                break;
            }
            canvas.drawText(e.getKey() + "  ·  " + Fmt.duration(e.getValue()), textX, y, paint);
            y += 66;
        }

        paint.setColor(Tok.color(R.attr.tok_signal));
        canvas.drawRect(0, h - 20, w, h, paint);
        return bmp;
    }

    /** This week against his own best week; never against anyone else. */
    private String weekDeltaText(Db db) {
        ZoneId zone = ZoneId.systemDefault();
        LocalDate today = LocalDate.now();
        LocalDate weekStart = today.minusDays(Fmt.weekdayColumn(today));
        long from = weekStart.atStartOfDay(zone).toInstant().toEpochMilli();
        long to = today.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli();
        long thisWeek = db.totalBetween(from, to);

        Map<LocalDate, Long> totals = db.dailyTotals();
        long best = 0L;
        LocalDate cursor = weekStart.minusWeeks(1);
        for (int w = 0; w < 26; w++) {
            long sum = 0L;
            for (int d = 0; d < 7; d++) {
                Long value = totals.get(cursor.plusDays(d));
                if (value != null) {
                    sum += value;
                }
            }
            if (sum > best) {
                best = sum;
            }
            cursor = cursor.minusWeeks(1);
        }
        if (best == 0L) {
            return getString(R.string.week_delta_none, Fmt.duration(thisWeek));
        }
        long diff = thisWeek - best;
        String sign = diff >= 0 ? "+" : "−";
        return getString(R.string.week_delta, Fmt.duration(thisWeek), sign,
                Fmt.duration(Math.abs(diff)));
    }

    private void refreshTodayExtras(Db db, long todayStart, long tomorrowStart) {


        Map<String, Integer> distractions = db.distractionsBetween(todayStart, tomorrowStart);
        int count = 0;
        String top = "";
        for (Map.Entry<String, Integer> e : distractions.entrySet()) {
            count += e.getValue();
            if (top.isEmpty()) {
                top = e.getKey();
            }
        }
        if (count == 0) {
            distractionLine.setText(R.string.dist_none);
        } else {
            distractionLine.setText(getString(R.string.dist_line, Fmt.num(count))
                    + " · " + getString(R.string.dist_top, appLabel(top)));
        }
    }

    private String appLabel(String pkg) {
        try {
            android.content.pm.PackageManager pm = requireContext().getPackageManager();
            return pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString();
        } catch (Exception e) {
            return pkg;
        }
    }



    /** A plain PNG of today: hours, streak, top subjects. No network, no external fonts. */



    private int longestStreak(Map<LocalDate, Long> totals) {
        // Streak.longest walks real calendar days in order; the old loop trusted the
        // map's iteration order, which a HashMap does not guarantee.
        com.studamic.app.data.Db db = Db.get(requireContext());
        return com.studamic.app.util.Streak.longest(db, totals, db.protectedDays());
    }

    /** Same width, height and side margins as Full history, stacked instead of squeezed. */
    private android.widget.LinearLayout.LayoutParams actionParams(View root) {
        android.widget.LinearLayout.LayoutParams params = new android.widget.LinearLayout.LayoutParams(
                android.view.ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(requireContext(), 48));
        params.topMargin = Ui.dp(requireContext(), 10);
        params.setMarginStart(0);
        params.setMarginEnd(0);
        return params;
    }

    private void refreshBadges() {
        android.widget.TextView line = getView() == null ? null
                : getView().findViewById(R.id.stats_badges);
        if (line == null) {
            return;
        }
        Db db = Db.get(requireContext());
        String text = BadgeMarks.global(requireContext(), db.cleanSessions(), db.hasFullPlanWeek());
        line.setText(text);
        line.setVisibility(text.isEmpty() ? View.GONE : View.VISIBLE);

        android.widget.TextView challenge = getView().findViewById(R.id.challenge_line);
        if (challenge != null) {
            challenge.setText(com.studamic.app.util.Challenges.monthLine(requireContext()));
        }
        android.widget.TextView season = getView().findViewById(R.id.season_line);
        if (season != null) {
            season.setText(com.studamic.app.util.Challenges.seasonLine(requireContext()));
        }
    }

    /** The last eight weeks or six months, with the average and actual against total time. */
    private void refreshTrend() {
        if (getContext() == null || trendChart == null) {
            return;
        }
        Db db = Db.get(getContext());
        java.time.ZoneId zone = java.time.ZoneId.systemDefault();
        java.time.LocalDate today = java.time.LocalDate.now();
        java.util.List<Long> values = new java.util.ArrayList<>();
        long actualTotal = 0L;
        if (trendByMonth) {
            for (int i = 5; i >= 0; i--) {
                java.time.YearMonth month = java.time.YearMonth.from(today).minusMonths(i);
                long from = month.atDay(1).atStartOfDay(zone).toInstant().toEpochMilli();
                long to = month.plusMonths(1).atDay(1).atStartOfDay(zone).toInstant().toEpochMilli();
                values.add(db.totalBetween(from, to));
                actualTotal += db.studiedBetween(from, to);
            }
        } else {
            java.time.LocalDate weekStart = com.studamic.app.ui.HeatmapView.weekStartOf(today);
            for (int i = 7; i >= 0; i--) {
                java.time.LocalDate start = weekStart.minusDays(7L * i);
                long from = start.atStartOfDay(zone).toInstant().toEpochMilli();
                long to = start.plusDays(7).atStartOfDay(zone).toInstant().toEpochMilli();
                values.add(db.totalBetween(from, to));
                actualTotal += db.studiedBetween(from, to);
            }
        }
        trendChart.setValues(values);
        long average = 0L;
        for (Long v : values) {
            average += v == null ? 0L : v;
        }
        average = average / Math.max(1, values.size());
        String averageText = Fmt.duration(average);
        String totalText = Fmt.duration(actualTotal);
        // Each number is said once: with almost no data the average and the total are the
        // same words, and the old sentence repeated them until it stopped meaning anything.
        if (actualTotal <= 0L) {
            trendSummary.setText(R.string.trend_summary_none);
        } else if (averageText.equals(totalText)) {
            trendSummary.setText(getString(R.string.trend_summary_flat, totalText));
        } else {
            trendSummary.setText(getString(R.string.trend_summary, averageText, totalText));
        }
        if (trendWeeks != null && trendMonths != null) {
            // the chosen range has to look chosen, not like two stray labels
            trendWeeks.setChecked(!trendByMonth);
            trendMonths.setChecked(trendByMonth);
        }
    }

    private void refreshBreakdown() {
        if (getContext() == null) {
            return;
        }
        Db db = Db.get(getContext());
        ZoneId zone = ZoneId.systemDefault();
        // The breakdown reads the same day the three cards read: the day picked in the
        // calendar when one is picked, today otherwise. Its week and month come from that
        // same day, so a day picked two months back never shows this month's subjects.
        LocalDate day = pickedDay == null ? LocalDate.now() : pickedDay;
        long[] window = StatsWindows.forDay(day, zone);
        long from;
        long to;
        if ("today".equals(period)) {
            from = window[0];
            to = window[1];
            breakdownTitle.setText(pickedDay == null
                    ? getString(R.string.stats_breakdown_today)
                    : getString(R.string.stats_breakdown_day, Fmt.dayLongYear(pickedDay)));
        } else if ("week".equals(period)) {
            from = window[2];
            to = window[3];
            breakdownTitle.setText(R.string.stats_breakdown_week);
        } else {
            from = window[4];
            to = window[5];
            breakdownTitle.setText(R.string.stats_breakdown_month);
        }
        Map<String, Long> per = db.perSubjectBetween(from, to);
        breakdown.removeAllViews();
        if (per.isEmpty()) {
            TextView tv = new TextView(getContext());
            tv.setText(R.string.stats_no_data);
            tv.setPadding(0, 12, 0, 12);
            breakdown.addView(tv);
            return;
        }
        LayoutInflater inflater = LayoutInflater.from(getContext());
        for (Map.Entry<String, Long> e : per.entrySet()) {
            View row = inflater.inflate(R.layout.item_subject_stat, breakdown, false);
            ((TextView) row.findViewById(R.id.row_name)).setText(e.getKey());
            ((TextView) row.findViewById(R.id.row_value)).setText(Fmt.duration(e.getValue()));
            breakdown.addView(row);
        }
    }

    private void refreshHeatmap() {
        if (getContext() == null) {
            return;
        }
        monthLabel.setText(Fmt.monthLabel(shownMonth));
        heatmap.setMonth(shownMonth);
        heatmap.setTotals(Db.get(getContext()).dailyTotals());
        heatmap.setSelected(pickedDay);
        if (getView() != null) {
            PlanView.bind(requireContext(),
                    getView().findViewById(R.id.plan_stats_rows), Db.get(getContext()));
            android.widget.TextView delta = getView().findViewById(R.id.week_delta_line);
            if (delta != null) {
                delta.setText(weekDeltaText(Db.get(getContext())));
            }
        }
    }

    /** Tapping a day shows it hour by hour; tapping the same day goes back to the week. */
    private void pickDay(LocalDate day, long totalMs) {
        pickedDay = day.equals(pickedDay) ? null : day;
        refreshAll();
    }

    private void showDaySessions(LocalDate day) {
        if (getContext() == null) {
            return;
        }
        List<Db.Session> sessions = Db.get(getContext()).sessionsOnDay(day);
        LinearLayout box = new LinearLayout(getContext());
        box.setOrientation(LinearLayout.VERTICAL);
        int pad = (int) (16 * getResources().getDisplayMetrics().density);
        box.setPadding(pad, pad, pad, pad);
        if (sessions.isEmpty()) {
            TextView tv = new TextView(getContext());
            tv.setText(R.string.stats_day_empty);
            box.addView(tv);
        } else {
            for (Db.Session s : sessions) {
                TextView tv = new TextView(getContext());
                tv.setGravity(Gravity.START);
                tv.setPadding(0, 8, 0, 8);
                tv.setText(s.subjectName + " · " + Fmt.time(s.startMs) + " - " + Fmt.time(s.endMs)
                        + " · " + Fmt.duration(s.durationMs));
                box.addView(tv);
            }
        }
        new AlertDialog.Builder(getContext())
                .setTitle(Fmt.dayLong(day))
                .setView(box)
                .setPositiveButton(R.string.ok, null)
                .show();
    }
}
