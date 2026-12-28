package com.studamic.app.ui;

import android.content.Context;
import android.util.AttributeSet;
import android.view.Gravity;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.Nullable;

import com.studamic.app.R;
import com.studamic.app.ui.Tok;
import com.studamic.app.data.Db;

/**
 * The streak, as a compact bar that sits directly above the bottom bar and stays there on every
 * screen. It is the same pencil-underlined figure the design draws, at footer size.
 */
public class StreakFooter extends LinearLayout {

    private final TextView label;
    private final TextView value;

    public StreakFooter(Context context) {
        super(context);
        label = new TextView(context);
        value = new TextView(context);
        init();
    }

    public StreakFooter(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        label = new TextView(context);
        value = new TextView(context);
        init();
    }

    private void init() {
        setOrientation(VERTICAL);
        setGravity(Gravity.CENTER_VERTICAL);
        setBackgroundColor(Tok.color(R.attr.tok_surface));
        int side = Math.round(26 * getResources().getDisplayMetrics().density);
        setPadding(side, dp(8), side, dp(6));

        label.setTextAppearance(getContext(), R.style.S_StreakLabel);
        label.setText(R.string.home_streak_label);
        // the figure now carries the whole sentence, so the caption would only repeat it
        label.setVisibility(GONE);
        addView(label);

        // a secondary fact: caption weight, so it never competes with the timer or Start
        value.setTextAppearance(getContext(), R.style.S_StreakLabel);
        value.setIncludeFontPadding(true);
        // One line, always. The bar sits directly under this strip, and a sentence that wrapped
        // to a second line after the first frame would move the tabs out from under a finger
        // that was already on them, which is how a first tap went to the wrong tab.
        value.setSingleLine(true);
        value.setEllipsize(android.text.TextUtils.TruncateAt.END);
        addView(value);
    }

    /** Reads the streak and draws it. Called when the shell resumes and after a session ends. */
    public void refresh() {
        Db db = Db.get(getContext());
        java.util.Map<java.time.LocalDate, Long> totals = db.dailyTotals();
        int days = com.studamic.app.util.Streak.current(db, totals, db.protectedDays());
        bind(days);
    }

    public void bind(int days) {
        // the bar says what it counts, in words that need no explaining: "studied 3 days in a row"
        CharSequence text = days <= 0
                ? getContext().getString(R.string.streak_none_yet)
                : getContext().getString(R.string.streak_sentence, Fmt.streak(getContext(), days));
        value.setText(text);
        // one weight for the whole sentence, in both languages
        value.setTextAppearance(getContext(), R.style.S_StreakLabel);
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
