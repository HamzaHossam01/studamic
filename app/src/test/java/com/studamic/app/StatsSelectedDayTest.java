package com.studamic.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;
import static org.robolectric.Shadows.shadowOf;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.os.Looper;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.fragment.app.Fragment;

import com.studamic.app.data.Db;
import com.studamic.app.ui.Fmt;
import com.studamic.app.ui.StatsWindows;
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
import java.util.List;

/**
 * The three cards under the chart read the day picked in the calendar - its own day, its week and
 * its month - not today, this week and this month.
 *
 * <p>The picked day sits two months back, so nothing another test leaves in the database can land
 * inside its day, week or month and the three cards must all read the same total.</p>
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
        ZoneId zone = ZoneId.systemDefault();
        LocalDate picked = today.minusMonths(2).withDayOfMonth(10);
        long morning = at(picked, 2);
        long afternoon = at(picked, 15);
        db.addSession(subject, morning, morning + 3_600_000L, 3_600_000L, "free");
        db.addSession(subject, afternoon, afternoon + 5_400_000L, 5_400_000L, "free");

        TabBar nav = activity.findViewById(R.id.bottom_nav);
        nav.setSelectedItemId(R.id.nav_stats);
        shadowOf(Looper.getMainLooper()).idle();
        Fragment stats = activity.getSupportFragmentManager().findFragmentById(R.id.container);

        // with no day picked the card reads today, whatever today holds
        long[] todayWindow = StatsWindows.forDay(today, zone);
        assertEquals("today's own total before picking",
                Fmt.duration(db.totalBetween(todayWindow[0], todayWindow[1])),
                ((TextView) stats.getView().findViewById(R.id.today_value)).getText().toString());

        Method pick = stats.getClass().getDeclaredMethod("pickDay", LocalDate.class, long.class);
        pick.setAccessible(true);
        pick.invoke(stats, picked, 9_000_000L);
        shadowOf(Looper.getMainLooper()).idle();

        List<Db.Session> inDay = db.sessionsOnDay(picked);
        for (Db.Session s : inDay) {
            System.out.println("session in the picked day: " + s.startMs + " for " + s.durationMs);
        }

        String day = ((TextView) stats.getView().findViewById(R.id.today_value)).getText().toString();
        String week = ((TextView) stats.getView().findViewById(R.id.week_value)).getText().toString();
        String month = ((TextView) stats.getView().findViewById(R.id.month_value)).getText().toString();

        assertEquals("the picked day's own hours", Fmt.duration(9_000_000L), day);
        assertNotEquals("the card no longer reads today", Fmt.duration(db.totalBetween(
                todayWindow[0], todayWindow[1])), day);
        assertEquals("the week that holds the picked day", Fmt.duration(9_000_000L), week);
        assertEquals("the month that holds the picked day", Fmt.duration(9_000_000L), month);

        // The subject breakdown is the other half of the same promise. The month tab is the
        // one shown by default, and with a day picked two months back it must read that
        // month's subject, not this month's. The day and week tabs read that same day.
        assertEquals("the picked month's subject", "رياضيات",
                subjectInBreakdown(stats, Fmt.duration(9_000_000L), "توزيع الشهر حسب المادة"));
        stats.getView().findViewById(R.id.period_today).performClick();
        shadowOf(Looper.getMainLooper()).idle();
        assertEquals("the picked day's subject", "رياضيات",
                subjectInBreakdown(stats, Fmt.duration(9_000_000L), Fmt.dayLongYear(picked)));
        stats.getView().findViewById(R.id.period_week).performClick();
        shadowOf(Looper.getMainLooper()).idle();
        assertEquals("the picked week's subject", "رياضيات",
                subjectInBreakdown(stats, Fmt.duration(9_000_000L), "توزيع الأسبوع حسب المادة"));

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

    /** The one subject row under the breakdown, checked against the heading it must carry. */
    private static String subjectInBreakdown(Fragment stats, String expectedHours, String heading) {
        TextView title = stats.getView().findViewById(R.id.breakdown_title);
        assertTrue("the breakdown heading should mention " + heading + " but was: " + title.getText(),
                title.getText().toString().contains(heading));
        LinearLayout rows = stats.getView().findViewById(R.id.breakdown_container);
        for (int i = 0; i < rows.getChildCount(); i++) {
            TextView name = rows.getChildAt(i).findViewById(R.id.row_name);
            TextView value = rows.getChildAt(i).findViewById(R.id.row_value);
            if (name != null && "رياضيات".equals(name.getText().toString())) {
                assertEquals("hours under that subject", expectedHours, value.getText().toString());
                return name.getText().toString();
            }
        }
        return "";
    }
}
