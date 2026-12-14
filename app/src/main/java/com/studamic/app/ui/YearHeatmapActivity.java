package com.studamic.app.ui;

import android.os.Bundle;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import com.studamic.app.R;
import com.studamic.app.data.Db;

import java.time.LocalDate;

/** One screen for the whole year of study days. */
public class YearHeatmapActivity extends com.studamic.app.ui.StudamicActivity {

    @Override
    protected void attachBaseContext(android.content.Context base) {
        super.attachBaseContext(com.studamic.app.util.AppLocale.wrap(base));
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        int pad = Math.round(16 * getResources().getDisplayMetrics().density);

        LinearLayout column = new LinearLayout(this);
        column.setOrientation(LinearLayout.VERTICAL);
        column.setPadding(pad, pad, pad, pad);
        column.setBackgroundColor(getColor(R.color.bg));

        final YearHeatmapView view = new YearHeatmapView(this);
        final TextView selected = new TextView(this);
        selected.setTextColor(Tok.color(R.attr.tok_ink_primary));
        selected.setTextSize(15f);
        selected.setPadding(0, pad, 0, 0);

        view.setOnDayClick((day, totalMs) -> {
            StringBuilder sb = new StringBuilder(Fmt.dayLong(day) + " · " + Fmt.duration(totalMs));
            for (Db.Session s : Db.get(this).sessionsOnDay(day)) {
                sb.append("\n").append(s.subjectName).append(" · ").append(Fmt.duration(s.durationMs));
            }
            selected.setText(sb.toString());
        });
        view.setData(LocalDate.now().getYear(), Db.get(this).dailyTotals());

        TextView hint = new TextView(this);
        hint.setText(R.string.year_hint);
        hint.setTextColor(Tok.color(R.attr.tok_ink_label));
        hint.setTextSize(13f);
        hint.setPadding(0, 0, 0, pad);

        column.addView(hint);
        column.addView(view);
        column.addView(selected);
        setContentView(column);

        if (getSupportActionBar() != null) {
            getSupportActionBar().setTitle(R.string.year_title);
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
        }
    }

    @Override
    public boolean onSupportNavigateUp() {
        finish();
        return true;
    }
}
