package com.studamic.app.ui;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

import com.studamic.app.R;
import com.studamic.app.data.Db;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Map;

/** Weekly targets per subject, split evenly across the seven days. */
public final class PlanView {

    private PlanView() {
    }

    /** The share of a weekly target that belongs to one day. */
    public static long dailyShareMs(int weeklyMinutes) {
        return weeklyMinutes * 60_000L / 7L;
    }

    public static long dailyShareTotalMs(Context ctx, Db db) {
        long total = 0L;
        for (int minutes : db.weeklyPlans().values()) {
            total += dailyShareMs(minutes);
        }
        return total;
    }

    public static void bind(Context ctx, LinearLayout container, Db db) {
        container.removeAllViews();
        Map<Long, Integer> plans = db.weeklyPlans();
        if (plans.isEmpty()) {
            container.setVisibility(View.GONE);
            return;
        }
        container.setVisibility(View.VISIBLE);
        ZoneId zone = ZoneId.systemDefault();
        LocalDate today = LocalDate.now();
        LocalDate weekStart = today.minusDays(Fmt.weekdayColumn(today));
        long from = weekStart.atStartOfDay(zone).toInstant().toEpochMilli();
        long to = today.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli();
        Map<String, Long> studied = db.perSubjectBetween(from, to);
        LayoutInflater inflater = LayoutInflater.from(ctx);

        for (Map.Entry<Long, Integer> entry : plans.entrySet()) {
            Db.Subject subject = db.subject(entry.getKey());
            if (subject == null) {
                continue;
            }
            long target = entry.getValue() * 60_000L;
            Long done = studied.get(subject.name);
            long doneMs = done == null ? 0L : done;
            View row = inflater.inflate(R.layout.item_plan_row, container, false);
            ((TextView) row.findViewById(R.id.plan_name)).setText(subject.name);
            ((TextView) row.findViewById(R.id.plan_value)).setText(
                    ctx.getString(R.string.plan_value, Fmt.duration(doneMs), Fmt.duration(target)));
            TextView badges = row.findViewById(R.id.plan_badges);
            long subjectTotal = 0L;
            Long total = db.subjectTotals().get(entry.getKey());
            subjectTotal = total == null ? 0L : total;
            badges.setText(com.studamic.app.ui.BadgeMarks.text(ctx, subjectTotal));
            badges.setVisibility(badges.getText().length() == 0 ? View.GONE : View.VISIBLE);
            ProgressBar bar = row.findViewById(R.id.plan_bar);
            bar.setProgress(target <= 0L ? 0 : (int) Math.min(100L, doneMs * 100L / target));
            container.addView(row);
        }
    }
}
