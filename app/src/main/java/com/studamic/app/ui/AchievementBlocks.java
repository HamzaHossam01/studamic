package com.studamic.app.ui;

import android.content.Context;
import android.graphics.Typeface;
import android.view.Gravity;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.core.content.ContextCompat;

import com.studamic.app.R;
import com.studamic.app.ui.Tok;
import com.studamic.app.util.Calls;
import com.studamic.app.util.DailyBadges;
import com.studamic.app.util.Ladder;
import com.studamic.app.util.Rewards;

import java.time.LocalDate;
import java.util.Map;

/**
 * The achievement blocks, built once so the owner's page and a member's profile show exactly the
 * same thing. Each block is measured in its own unit and carries its own heading, which is why
 * «أسطورة» (hours ladder) and «أسطوري» (points level) are never read as the same name.
 */
public final class AchievementBlocks {

    /** Everything the blocks need about one person, whether it is the owner or a member. */
    public static class Person {
        public long lifetimeMs;
        public int answered;
        public int points;
        public Map<LocalDate, Long> days;
        /** For someone else's profile: how many times each daily step was reached. */
        public int[] dayCounts;
        public Map<Long, Long> subjectTotals;
        public java.util.List<com.studamic.app.data.Db.Subject> subjects;
        public int cleanSessions;
        public boolean fullPlanWeek;
    }

    private AchievementBlocks() {
    }

    public static LinearLayout card(Context ctx, LinearLayout list, int titleRes) {
        LinearLayout card = new LinearLayout(ctx);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackgroundResource(R.drawable.bg_card);
        int pad = Ui.dp(ctx, 16);
        card.setPadding(pad, pad, pad, pad);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        params.bottomMargin = Ui.dp(ctx, 12);
        list.addView(card, params);

        TextView title = new TextView(ctx);
        title.setText(titleRes);
        title.setTextSize(13f);
        title.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        title.setTextColor(Tok.color(R.attr.tok_ink_label));
        title.setPadding(0, 0, 0, Ui.dp(ctx, 8));
        card.addView(title);
        return card;
    }

    /** Same as {@link #line}, but the colour is a theme token, so every theme and language matches. */
    public static TextView lineTok(Context ctx, LinearLayout parent, String text, int attrRes,
                                   float size, boolean bold) {
        TextView view = new TextView(ctx);
        view.setText(text);
        view.setTextSize(size);
        view.setTextColor(Tok.color(ctx, attrRes));
        if (bold) {
            view.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        }
        parent.addView(view);
        return view;
    }

    public static TextView line(Context ctx, LinearLayout parent, String text, int colorRes,
                                float size, boolean bold) {
        TextView view = new TextView(ctx);
        view.setText(text);
        view.setTextSize(size);
        view.setTextColor(ContextCompat.getColor(ctx, colorRes));
        if (bold) {
            view.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        }
        parent.addView(view);
        return view;
    }

    public static void ladder(Context ctx, LinearLayout list, long lifetimeMs) {
        LinearLayout card = card(ctx, list, R.string.achievements_ladder);
        TextView note = lineTok(ctx, card, ctx.getString(R.string.achievements_ladder_note),
                R.attr.tok_ink_label, 12f, false);
        note.setPadding(0, Ui.dp(ctx, 2), 0, Ui.dp(ctx, 10));

        int reached = Ladder.reached(lifetimeMs);
        if (reached <= 0) {
            // nothing reached yet: the block is not drawn at all, rather than a list of levels
            // nobody has
            list.removeView(card);
            return;
        }
        // only the levels already reached: the ones above are not shown as something still owed
        for (int i = 0; i < reached && i < Ladder.count(); i++) {
            boolean has = true;
            LinearLayout row = new LinearLayout(ctx);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(0, Ui.dp(ctx, 7), 0, Ui.dp(ctx, 7));

            TextView chip = new TextView(ctx);
            int size = Ui.dp(ctx, 30);
            chip.setGravity(Gravity.CENTER);
            chip.setText(Fmt.num(i + 1));
            chip.setTextSize(13f);
            chip.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
            chip.setBackgroundResource(has ? R.drawable.bg_chip_on : R.drawable.bg_chip_off);
            chip.setTextColor(Tok.color(ctx,
                    has ? R.attr.tok_signal_ink : R.attr.tok_ink_label));
            chip.setAlpha(has ? 1f : 0.55f);
            LinearLayout.LayoutParams chipParams = new LinearLayout.LayoutParams(size, size);
            chipParams.setMarginEnd(Ui.dp(ctx, 10));
            row.addView(chip, chipParams);

            TextView name = new TextView(ctx);
            name.setText(Ladder.nameRes(i));
            name.setTextSize(15f);
            name.setTextColor(Tok.color(ctx,
                    has ? R.attr.tok_ink_primary : R.attr.tok_ink_label));
            name.setAlpha(has ? 1f : 0.6f);
            name.setTypeface(Typeface.DEFAULT, has ? Typeface.BOLD : Typeface.NORMAL);
            row.addView(name, new LinearLayout.LayoutParams(0,
                    LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

            TextView hours = new TextView(ctx);
            hours.setText(ctx.getString(R.string.ladder_hours, Fmt.num(Ladder.HOURS[i])));
            hours.setTextSize(12f);
            hours.setTextColor(Tok.color(R.attr.tok_ink_label));
            hours.setAlpha(has ? 1f : 0.6f);
            LinearLayout.LayoutParams hoursParams = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT);
            hoursParams.setMarginStart(Ui.dp(ctx, 10));
            row.addView(hours, hoursParams);
            card.addView(row);
        }

        if (reached >= Ladder.count()) {
            TextView tail = lineTok(ctx, card, ctx.getString(R.string.achievements_all_done),
                    R.attr.tok_ink_secondary, 12f, true);
            tail.setPadding(0, Ui.dp(ctx, 8), 0, 0);
        }
    }

    public static void daily(Context ctx, LinearLayout list, int[] counts, boolean[] today) {
        LinearLayout card = card(ctx, list, R.string.achievements_days);
        TextView note = lineTok(ctx, card, ctx.getString(R.string.achievements_days_note),
                R.attr.tok_ink_label, 12f, false);
        note.setPadding(0, Ui.dp(ctx, 2), 0, Ui.dp(ctx, 10));
        int shown = 0;
        for (int i = 0; i < DailyBadges.count(); i++) {
            int timesNow = counts == null || i >= counts.length ? 0 : counts[i];
            if (timesNow <= 0) {
                // a step nobody has reached is not shown at all
                continue;
            }
            shown++;
            LinearLayout row = new LinearLayout(ctx);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(0, Ui.dp(ctx, 7), 0, Ui.dp(ctx, 7));

            boolean reached = today != null && i < today.length && today[i];
            TextView name = new TextView(ctx);
            name.setText(DailyBadges.nameRes(i));
            name.setTextSize(15f);
            name.setTextColor(Tok.color(R.attr.tok_ink_primary));
            name.setTypeface(Typeface.DEFAULT, reached ? Typeface.BOLD : Typeface.NORMAL);
            row.addView(name, new LinearLayout.LayoutParams(0,
                    LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

            int times = counts == null || i >= counts.length ? 0 : counts[i];
            TextView count = new TextView(ctx);
            count.setText(ctx.getResources().getQuantityString(R.plurals.day_badge_times, times, times));
            count.setTextSize(12f);
            count.setTextColor(Tok.color(R.attr.tok_ink_label));
            LinearLayout.LayoutParams countParams = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT);
            countParams.setMarginStart(Ui.dp(ctx, 10));
            row.addView(count, countParams);

            if (reached) {
                TextView mark = new TextView(ctx);
                mark.setText(R.string.day_badge_today_yes);
                mark.setTextSize(12f);
                mark.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
                mark.setTextColor(Tok.color(R.attr.tok_signal_ink));
                LinearLayout.LayoutParams markParams = new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.WRAP_CONTENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT);
                markParams.setMarginStart(Ui.dp(ctx, 8));
                row.addView(mark, markParams);
            }
            card.addView(row);
        }
        if (shown == 0) {
            list.removeView(card);
        }
    }

    /** The owner's own page: the counts and today's marks come from the day-by-day history. */
    public static void daily(Context ctx, LinearLayout list, Map<LocalDate, Long> days) {
        daily(ctx, list, DailyBadges.counts(days), DailyBadges.reachedToday(days));
    }

    public static void calls(Context ctx, LinearLayout list, int answered) {
        if (answered <= 0) {
            // no invitation answered yet: nothing to show, and nothing to aim at
            return;
        }
        LinearLayout card = card(ctx, list, R.string.achievements_calls);
        TextView title = new TextView(ctx);
        title.setText(Calls.titleRes());
        title.setSingleLine(true);
        title.setEllipsize(android.text.TextUtils.TruncateAt.END);
        title.setTextSize(17f);
        title.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        title.setTextColor(Tok.color(R.attr.tok_ink_primary));
        card.addView(title);

        TextView count = new TextView(ctx);
        count.setText(ctx.getResources().getQuantityString(R.plurals.calls_answered, answered,
                answered));
        count.setTextSize(12f);
        count.setTextColor(Tok.color(R.attr.tok_ink_label));
        count.setPadding(0, Ui.dp(ctx, 3), 0, 0);
        card.addView(count);

        if (answered >= Calls.TIERS[Calls.TIERS.length - 1]) {
            TextView note = lineTok(ctx, card, ctx.getString(R.string.achievements_all_done),
                    R.attr.tok_ink_secondary, 12f, true);
            note.setPadding(0, Ui.dp(ctx, 8), 0, 0);
        }
    }

    public static void level(Context ctx, LinearLayout list, int points) {
        LinearLayout card = card(ctx, list, R.string.achievements_level);
        TextView note = lineTok(ctx, card, ctx.getString(R.string.achievements_level_note),
                R.attr.tok_ink_label, 12f, false);
        note.setPadding(0, Ui.dp(ctx, 2), 0, Ui.dp(ctx, 10));

        LinearLayout row = new LinearLayout(ctx);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        TextView name = new TextView(ctx);
        name.setText(Rewards.tierNameRes(points));
        name.setTextSize(16f);
        name.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        name.setTextColor(Tok.color(R.attr.tok_ink_primary));
        row.addView(name, new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        TextView value = new TextView(ctx);
        value.setText(ctx.getString(R.string.level_points, Fmt.num(Rewards.intoLevel(points)),
                Fmt.num(Rewards.POINTS_PER_LEVEL)));
        value.setTextSize(12f);
        value.setTextColor(Tok.color(R.attr.tok_ink_label));
        row.addView(value);
        card.addView(row);
    }

    public static void subjects(Context ctx, LinearLayout list, Person person) {
        if (person.subjectTotals == null || person.subjectTotals.isEmpty()
                || person.subjects == null) {
            return;
        }
        LinearLayout card = card(ctx, list, R.string.achievements_subjects);
        String global = BadgeMarks.global(ctx, person.cleanSessions, person.fullPlanWeek);
        if (!global.isEmpty()) {
            TextView line = lineTok(ctx, card, global, R.attr.tok_ink_secondary, 13f, true);
            line.setPadding(0, 0, 0, Ui.dp(ctx, 8));
        }
        int shown = 0;
        for (com.studamic.app.data.Db.Subject subject : person.subjects) {
            Long total = person.subjectTotals.get(subject.id);
            if (total == null || total <= 0L) {
                continue;
            }
            String marks = BadgeMarks.text(ctx, total);
            if (marks.isEmpty()) {
                continue;
            }
            LinearLayout row = new LinearLayout(ctx);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setPadding(0, Ui.dp(ctx, 5), 0, Ui.dp(ctx, 5));
            TextView name = new TextView(ctx);
            name.setText(subject.name);
            name.setTextSize(14f);
            name.setTextColor(Tok.color(R.attr.tok_ink_primary));
            row.addView(name, new LinearLayout.LayoutParams(0,
                    LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
            TextView value = new TextView(ctx);
            value.setText(marks);
            value.setTextSize(12f);
            value.setTextColor(Tok.color(R.attr.tok_signal_ink));
            row.addView(value);
            card.addView(row);
            shown++;
        }
        if (shown == 0) {
            list.removeView(card);
        }
    }
}
