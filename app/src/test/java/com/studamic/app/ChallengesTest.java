package com.studamic.app;

import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import static org.robolectric.Shadows.shadowOf;

import android.os.Looper;
import android.view.View;
import android.widget.TextView;

import androidx.fragment.app.Fragment;

import com.studamic.app.ui.TabBar;
import com.studamic.app.data.Db;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/** The monthly challenge and the season title show up, with real numbers. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class ChallengesTest {

    @Test
    public void statsShowsChallengeAndSeasonLines() {
        MainActivity activity = Robolectric.buildActivity(MainActivity.class).setup().get();
        Db db = Db.get(activity);
        long subject = db.addSubject("Math", 0xFF1E6BFF);
        long now = System.currentTimeMillis();
        for (int i = 0; i < 4; i++) {
            long start = now - (i + 1L) * 86_400_000L;
            db.addSession(subject, start, start + 3_600_000L, 3_600_000L, "free");
        }

        TabBar nav = activity.findViewById(R.id.bottom_nav);
        nav.setSelectedItemId(R.id.nav_stats);
        shadowOf(Looper.getMainLooper()).idle();

        Fragment fragment = activity.getSupportFragmentManager().findFragmentById(R.id.container);
        assertNotNull(fragment);
        View view = fragment.getView();
        assertNotNull(view);

        TextView challenge = view.findViewById(R.id.challenge_line);
        TextView season = view.findViewById(R.id.season_line);
        assertNotNull(challenge);
        assertNotNull(season);
        assertTrue("challenge line was: " + challenge.getText(),
                challenge.getText().toString().contains("تحدي الشهر"));
        assertTrue("season line was: " + season.getText(),
                season.getText().toString().contains("بطل"));
    }
}
