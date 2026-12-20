package com.studamic.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;
import static org.robolectric.Shadows.shadowOf;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.os.Looper;
import android.view.View;
import android.widget.TextView;

import androidx.fragment.app.Fragment;

import com.studamic.app.data.Db;
import com.studamic.app.ui.Fmt;
import com.studamic.app.ui.HeatmapView;
import com.studamic.app.ui.TabBar;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

import java.io.File;
import java.io.FileOutputStream;
import java.lang.reflect.Method;
import java.time.LocalDate;
import java.time.ZoneId;

/**
 * The three cards under the chart read the day picked in the calendar - its own day, its week and
 * its month - not today, this week and this month.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, qualifiers = "ar-w390dp-h844dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class StatsSelectedDayTest {

    private static final int W = 1170;
    private static final int H = 2532;

    private static long at(LocalDate day, int hour) {
        return day.atTime(hour, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli();
    }

    @Test
    public void pickingADayMovesTheThreeCardsToThatDay() throws Exception {
        MainActivity activity = Robolectric.buildActivity(MainActivity.class).setup().get();
        Db db = Db.get(activity);
        long subject = db.addSubject("رياضيات", 0xFF1E6BFF);

        LocalDate today = LocalDate.now();
        // a day earlier in this month that is not today, so "the picked day" and "today" differ
        LocalDate picked = today.withDayOfMonth(today.getDayOfMonth() == 1 ? 2 : 1);
        long morning = at(picked, 2);
        long afternoon = at(picked, 15);
        db.addSession(subject, morning, morning + 3_600_000L, 3_600_000L, "free");
        db.addSession(subject, afternoon, afternoon + 5_400_000L, 5_400_000L, "free");
        long todayStart = at(today, 10);
        db.addSession(subject, todayStart, todayStart + 2_700_000L, 2_700_000L, "free");

        TabBar nav = activity.findViewById(R.id.bottom_nav);
        nav.setSelectedItemId(R.id.nav_stats);
        shadowOf(Looper.getMainLooper()).idle();
        Fragment stats = activity.getSupportFragmentManager().findFragmentById(R.id.container);

        // before a day is picked the cards read today
        assertEquals("today's own total before picking",
                Fmt.duration(2_700_000L),
                ((TextView) stats.getView().findViewById(R.id.today_value)).getText().toString());

        Method pick = stats.getClass().getDeclaredMethod("pickDay", LocalDate.class, long.class);
        pick.setAccessible(true);
        pick.invoke(stats, picked, 9_000_000L);
        shadowOf(Looper.getMainLooper()).idle();

        String day = ((TextView) stats.getView().findViewById(R.id.today_value)).getText().toString();
        String week = ((TextView) stats.getView().findViewById(R.id.week_value)).getText().toString();
        String month = ((TextView) stats.getView().findViewById(R.id.month_value)).getText().toString();

        assertEquals("the picked day's own hours", Fmt.duration(9_000_000L), day);
        assertNotEquals("the card no longer reads today", Fmt.duration(2_700_000L), day);
        boolean sameWeek = HeatmapView.weekStartOf(picked).equals(HeatmapView.weekStartOf(today));
        assertEquals("the week that holds the picked day",
                Fmt.duration(sameWeek ? 11_700_000L : 9_000_000L), week);
        assertEquals("the month that holds the picked day",
                Fmt.duration(11_700_000L), month);

        View decor = activity.getWindow().getDecorView();
        shadowOf(Looper.getMainLooper()).idle();
        decor.measure(View.MeasureSpec.makeMeasureSpec(W, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(H, View.MeasureSpec.EXACTLY));
        decor.layout(0, 0, W, H);
        shadowOf(Looper.getMainLooper()).idle();
        Bitmap bitmap = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
        decor.draw(new Canvas(bitmap));
        File out = new File("/tmp/shot-stats-picked-day.png");
        FileOutputStream stream = new FileOutputStream(out);
        bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream);
        stream.close();
    }
}
