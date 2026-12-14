package com.studamic.app;

import android.graphics.Typeface;
import android.os.Bundle;
import android.view.Gravity;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import com.studamic.app.data.Db;
import com.studamic.app.data.Prefs;
import com.studamic.app.ui.Tok;
import com.studamic.app.ui.AchievementBlocks;
import com.studamic.app.ui.Fmt;
import com.studamic.app.ui.Ui;
import com.studamic.app.util.Calls;
import com.studamic.app.util.Ladder;
import com.studamic.app.util.Rewards;

import java.util.Map;

/**
 * الإنجازات: where everything the account earned is collected in one place instead of being
 * scattered marks. Three separate blocks, each with its own heading, because they are measured
 * in different things: the hours ladder counts study hours since the first session, the points
 * level counts points, and the calls badge counts answered invitations. Keeping them apart is
 * also why «أسطورة» and «أسطوري» are never read as the same thing.
 */
public class AchievementsActivity extends com.studamic.app.ui.StudamicActivity {

    @Override
    protected void attachBaseContext(android.content.Context base) {
        super.attachBaseContext(com.studamic.app.util.AppLocale.wrap(base));
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_achievements);
        com.studamic.app.ui.Ui.padForSystemBar(findViewById(R.id.achievements_list));
        findViewById(R.id.screen_back).setOnClickListener(v -> finish());
        if (getSupportActionBar() != null) {
            getSupportActionBar().setTitle(R.string.achievements_title);
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
        }
        LinearLayout list = findViewById(R.id.achievements_list);
        Db db = Db.get(this);
        Prefs prefs = new Prefs(this);

        AchievementBlocks.Person person = new AchievementBlocks.Person();
        // Lifetime hours: the phone's own total, or the account's number when it is higher, so a
        // fresh install does not drop back to the first step.
        person.lifetimeMs = Math.max(db.totalStudyMs(), prefs.lifetimeFloorMs());
        person.answered = db.answeredInvites();
        person.points = db.pointsTotal();
        person.days = db.dailyTotals();
        person.subjectTotals = db.subjectTotals();
        person.subjects = db.subjects();
        person.cleanSessions = db.cleanSessions();
        person.fullPlanWeek = db.hasFullPlanWeek();

        AchievementBlocks.ladder(this, list, person.lifetimeMs);
        AchievementBlocks.daily(this, list, person.days);
        AchievementBlocks.calls(this, list, person.answered);
        AchievementBlocks.level(this, list, person.points);
        AchievementBlocks.subjects(this, list, person);
    }

    @Override
    public boolean onSupportNavigateUp() {
        finish();
        return true;
    }

    // ------------------------------------------------------------------ blocks

    private void buildLadder(LinearLayout list, long lifetimeMs) {
        LinearLayout card = card(list, R.string.achievements_ladder);
        TextView note = line(card, getString(R.string.achievements_ladder_note),
                R.color.text_secondary, 12f, false);
        note.setPadding(0, Ui.dp(this, 2), 0, Ui.dp(this, 10));

        int reached = Ladder.reached(lifetimeMs);
        for (int i = 0; i < Ladder.count(); i++) {
            boolean has = i < reached;
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(0, Ui.dp(this, 7), 0, Ui.dp(this, 7));

            TextView chip = new TextView(this);
            int size = Ui.dp(this, 30);
            chip.setLayoutParams(new LinearLayout.LayoutParams(size, size));
            chip.setGravity(Gravity.CENTER);
            chip.setText(Fmt.num(i + 1));
            chip.setTextSize(13f);
            chip.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
            chip.setBackgroundResource(has ? R.drawable.bg_chip_on : R.drawable.bg_chip_off);
            chip.setTextColor(Tok.color(this,
                    has ? R.attr.tok_signal_ink : R.attr.tok_ink_label));
            chip.setAlpha(has ? 1f : 0.55f);
            LinearLayout.LayoutParams chipParams = new LinearLayout.LayoutParams(size, size);
            chipParams.setMarginEnd(Ui.dp(this, 10));
            row.addView(chip, chipParams);

            TextView name = new TextView(this);
            name.setText(Ladder.nameRes(i));
            name.setTextSize(15f);
            name.setTextColor(Tok.color(this,
                    has ? R.attr.tok_ink_primary : R.attr.tok_ink_label));
            name.setAlpha(has ? 1f : 0.6f);
            name.setTypeface(Typeface.DEFAULT, has ? Typeface.BOLD : Typeface.NORMAL);
            row.addView(name, new LinearLayout.LayoutParams(0,
                    LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

            TextView hours = new TextView(this);
            hours.setText(getString(R.string.ladder_hours, Fmt.num(Ladder.HOURS[i])));
            hours.setTextSize(12f);
            hours.setTextColor(Tok.color(R.attr.tok_ink_label));
            hours.setAlpha(has ? 1f : 0.6f);
            row.addView(hours);
            card.addView(row);
        }

        long next = Ladder.nextHours(lifetimeMs);
        String footer = reached >= Ladder.count()
                ? getString(R.string.achievements_all_done)
                : getString(R.string.ladder_next, Fmt.num(next));
        TextView tail = line(card, footer, R.color.accent_soft, 12f, true);
        tail.setPadding(0, Ui.dp(this, 8), 0, 0);
    }

    private void buildDaily(LinearLayout list, Db db) {
        java.util.Map<java.time.LocalDate, Long> days = db.dailyTotals();
        LinearLayout card = card(list, R.string.achievements_days);
        TextView note = line(card, getString(R.string.achievements_days_note),
                R.color.text_secondary, 12f, false);
        note.setPadding(0, Ui.dp(this, 2), 0, Ui.dp(this, 10));
        for (int i = 0; i < com.studamic.app.util.DailyBadges.count(); i++) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(0, Ui.dp(this, 7), 0, Ui.dp(this, 7));

            boolean today = com.studamic.app.util.DailyBadges.reachedToday(days, i);
            TextView name = new TextView(this);
            name.setText(com.studamic.app.util.DailyBadges.nameRes(i));
            name.setTextSize(15f);
            name.setTextColor(Tok.color(R.attr.tok_ink_primary));
            name.setTypeface(Typeface.DEFAULT, today ? Typeface.BOLD : Typeface.NORMAL);
            row.addView(name, new LinearLayout.LayoutParams(0,
                    LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

            int times = com.studamic.app.util.DailyBadges.times(days, i);
            TextView count = new TextView(this);
            count.setText(getString(R.string.day_badge_times, Fmt.num(times)));
            count.setTextSize(12f);
            count.setTextColor(Tok.color(R.attr.tok_ink_label));
            count.setPadding(0, 0, Ui.dp(this, 10), 0);
            row.addView(count);

            if (today) {
                TextView mark = new TextView(this);
                mark.setText(R.string.day_badge_today_yes);
                mark.setTextSize(12f);
                mark.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
                mark.setTextColor(Tok.color(R.attr.tok_signal_ink));
                row.addView(mark);
            }
            card.addView(row);
        }
    }

    private void buildCalls(LinearLayout list, int answered) {
        LinearLayout card = card(list, R.string.achievements_calls);
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);

        TextView title = new TextView(this);
        title.setText(Calls.titleRes());
        title.setSingleLine(true);
        title.setEllipsize(android.text.TextUtils.TruncateAt.END);
        title.setTextSize(17f);
        title.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        title.setTextColor(Tok.color(R.attr.tok_ink_primary));
        row.addView(title, new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        TextView count = new TextView(this);
        count.setText(getResources().getQuantityString(R.plurals.calls_answered, answered,
                answered));
        count.setTextSize(12f);
        count.setTextColor(Tok.color(R.attr.tok_ink_label));
        count.setSingleLine(true);
        LinearLayout.LayoutParams countParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        // Room between the name and the number, so a right-to-left name and a left-to-right
        // count never touch.
        countParams.setMarginStart(Ui.dp(this, 12));
        row.addView(count, countParams);
        card.addView(row);

        int nextStep = Calls.nextTierAt(answered);
        String progress = answered >= Calls.TIERS[Calls.TIERS.length - 1]
                ? getString(R.string.achievements_all_done)
                : getResources().getQuantityString(R.plurals.achievements_calls_next,
                nextStep, Fmt.num(nextStep));
        TextView note = line(card, progress, R.color.accent_soft, 12f, true);
        note.setPadding(0, Ui.dp(this, 8), 0, 0);
    }

    private void buildLevel(LinearLayout list, int points) {
        LinearLayout card = card(list, R.string.achievements_level);
        TextView note = line(card, getString(R.string.achievements_level_note),
                R.color.text_secondary, 12f, false);
        note.setPadding(0, Ui.dp(this, 2), 0, Ui.dp(this, 10));

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        TextView name = new TextView(this);
        name.setText(Rewards.tierNameRes(points));
        name.setTextSize(16f);
        name.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        name.setTextColor(Tok.color(R.attr.tok_ink_primary));
        row.addView(name, new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        TextView value = new TextView(this);
        value.setText(getString(R.string.level_points, Fmt.num(Rewards.intoLevel(points)),
                Fmt.num(Rewards.POINTS_PER_LEVEL)));
        value.setTextSize(12f);
        value.setTextColor(Tok.color(R.attr.tok_ink_label));
        row.addView(value);
        card.addView(row);
    }

    private void buildSubjectBadges(LinearLayout list, Db db) {
        Map<Long, Long> totals = db.subjectTotals();
        if (totals.isEmpty()) {
            return;
        }
        LinearLayout card = card(list, R.string.achievements_subjects);
        String global = com.studamic.app.ui.BadgeMarks.global(this, db.cleanSessions(),
                db.hasFullPlanWeek());
        if (!global.isEmpty()) {
            TextView line = line(card, global, R.color.accent_soft, 13f, true);
            line.setPadding(0, 0, 0, Ui.dp(this, 8));
        }
        for (Db.Subject subject : db.subjects()) {
            Long total = totals.get(subject.id);
            if (total == null || total <= 0L) {
                continue;
            }
            String marks = com.studamic.app.ui.BadgeMarks.text(this, total);
            if (marks.isEmpty()) {
                continue;
            }
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setPadding(0, Ui.dp(this, 5), 0, Ui.dp(this, 5));
            TextView name = new TextView(this);
            name.setText(subject.name);
            name.setTextSize(14f);
            name.setTextColor(Tok.color(R.attr.tok_ink_primary));
            row.addView(name, new LinearLayout.LayoutParams(0,
                    LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
            TextView value = new TextView(this);
            value.setText(marks);
            value.setTextSize(12f);
            value.setTextColor(Tok.color(R.attr.tok_signal_ink));
            row.addView(value);
            card.addView(row);
        }
    }

    // ------------------------------------------------------------------ pieces

    private LinearLayout card(LinearLayout list, int titleRes) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackgroundResource(R.drawable.bg_card);
        int pad = Ui.dp(this, 16);
        card.setPadding(pad, pad, pad, pad);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        params.bottomMargin = Ui.dp(this, 12);
        list.addView(card, params);

        TextView title = new TextView(this);
        title.setText(titleRes);
        title.setTextSize(13f);
        title.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        title.setTextColor(Tok.color(R.attr.tok_ink_label));
        title.setPadding(0, 0, 0, Ui.dp(this, 8));
        card.addView(title);
        return card;
    }

    private TextView line(LinearLayout parent, String text, int colorRes, float size,
                          boolean bold) {
        TextView view = new TextView(this);
        view.setText(text);
        view.setTextSize(size);
        view.setTextColor(ContextCompat.getColor(this, colorRes));
        if (bold) {
            view.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        }
        parent.addView(view);
        return view;
    }
}
