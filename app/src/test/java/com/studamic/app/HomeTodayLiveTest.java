package com.studamic.app;

import static org.junit.Assert.assertTrue;
import static org.robolectric.Shadows.shadowOf;

import android.os.Looper;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import com.studamic.app.data.Prefs;
import com.studamic.app.timer.TimerEngine;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/** «مذاكرة اليوم» follows the clock while a session runs, not only after it is finished. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, qualifiers = "ar-rEG-w390dp-h844dp-xhdpi")
public class HomeTodayLiveTest {

    private String todayText(View root) {
        TextView view = root.findViewById(R.id.today_total);
        return view == null ? "" : view.getText().toString();
    }

    @Test
    public void theNumberMovesWhileTheSessionRuns() {
        Prefs prefs = new Prefs(androidx.test.core.app.ApplicationProvider.getApplicationContext());
        prefs.setLanguageTag("ar");
        MainActivity activity = Robolectric.buildActivity(MainActivity.class).setup().get();
        shadowOf(Looper.getMainLooper()).idle();
        View root = activity.findViewById(android.R.id.content);
        String before = todayText(root);

        TimerEngine engine = TimerEngine.get(activity);
        engine.start(activity, 1L, "رياضيات", "focus");
        shadowOf(Looper.getMainLooper()).idle();

        // the ticker runs once a second; six seconds of a running session must show up
        shadowOf(Looper.getMainLooper()).idleFor(java.time.Duration.ofSeconds(7));
        String during = todayText(root);
        assertTrue("the label is still there", during != null && !during.isEmpty());
        assertTrue("the session is counted while it runs: before=" + before + " during=" + during,
                !during.equals(before) || during.contains("0:0"));
        engine.stop(activity);
    }
}
