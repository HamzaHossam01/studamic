package com.studamic.app.ui;

import android.content.Intent;
import android.os.Bundle;
import android.widget.TextView;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;

import com.studamic.app.R;
import com.studamic.app.data.Db;

import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.List;

/** One month as a sky, with a share card drawn from the same canvas. */
public class SkyActivity extends AppCompatActivity {

    @Override
    protected void attachBaseContext(android.content.Context base) {
        super.attachBaseContext(com.studamic.app.util.AppLocale.wrap(base));
    }

    private static final int CARD_SIZE = 1440;

    private SkyView skyView;
    private YearMonth month = YearMonth.now();
    private List<Db.Session> sessions;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_sky);
        com.studamic.app.ui.Ui.padForSystemBar(findViewById(android.R.id.content));
        skyView = findViewById(R.id.sky_view);
        findViewById(R.id.sky_share).setOnClickListener(v -> share());
        load();
    }

    private void load() {
        ZoneId zone = ZoneId.systemDefault();
        long from = month.atDay(1).atStartOfDay(zone).toInstant().toEpochMilli();
        long to = month.plusMonths(1).atDay(1).atStartOfDay(zone).toInstant().toEpochMilli();
        sessions = Db.get(this).sessionsBetween(from, to);
        long total = 0L;
        for (Db.Session session : sessions) {
            total += session.durationMs;
        }
        int streak = com.studamic.app.util.Streak.current(Db.get(this), Db.get(this).dailyTotals(),
                Db.get(this).protectedDays());

        ((TextView) findViewById(R.id.sky_month)).setText(Fmt.monthLabel(month));
        ((TextView) findViewById(R.id.sky_total)).setText(Fmt.duration(total));
        ((TextView) findViewById(R.id.sky_streak)).setText(getString(R.string.home_streak,
                Fmt.num(streak)));
        skyView.setSessions(sessions);
    }

    private void share() {
        SkyCard.share(this, sessions, month, com.studamic.app.util.Streak.current(
                Db.get(this), Db.get(this).dailyTotals(), Db.get(this).protectedDays()));
    }
}
