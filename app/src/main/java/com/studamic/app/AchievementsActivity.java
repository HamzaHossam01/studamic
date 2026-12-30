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

}
