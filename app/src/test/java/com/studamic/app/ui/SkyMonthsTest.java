package com.studamic.app.ui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;
import static org.robolectric.Shadows.shadowOf;

import android.os.Looper;
import android.view.View;
import android.widget.TextView;

import com.studamic.app.MainActivity;
import com.studamic.app.R;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.time.YearMonth;

/**
 * The two arrows on the sky card walk the months. They used to die at the newest month with
 * nothing behind it, which on a phone that has only ever studied this month meant two arrows
 * that looked broken; they now open every month of the last two years, empty or not.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class SkyMonthsTest {

    private void idle() {
        shadowOf(Looper.getMainLooper()).idle();
    }

    @Test
    public void theArrowsWalkTheMonthsEvenWithNothingBehind() {
        MainActivity activity = Robolectric.buildActivity(MainActivity.class).setup().get();
        idle();
        View prev = activity.findViewById(R.id.home_sky_prev);
        View next = activity.findViewById(R.id.home_sky_next);
        TextView label = activity.findViewById(R.id.home_sky_month);

        assertEquals(Fmt.monthLabel(YearMonth.now()), label.getText().toString());
        assertTrue("the back arrow must open a month even when no session is older", prev.isEnabled());
        assertFalse("there is no month after this one", next.isEnabled());

        prev.performClick();
        idle();

        assertEquals(Fmt.monthLabel(YearMonth.now().minusMonths(1)), label.getText().toString());
        assertTrue(next.isEnabled());
        assertNotEquals(Fmt.monthLabel(YearMonth.now()), label.getText().toString());
    }

    @Test
    public void theArrowsStopTwoYearsBackAndAtThisMonth() {
        MainActivity activity = Robolectric.buildActivity(MainActivity.class).setup().get();
        idle();
        View prev = activity.findViewById(R.id.home_sky_prev);
        View next = activity.findViewById(R.id.home_sky_next);
        TextView label = activity.findViewById(R.id.home_sky_month);

        for (int i = 0; i < HomeFragment.SKY_FLOOR_MONTHS; i++) {
            prev.performClick();
            idle();
        }
        assertEquals(Fmt.monthLabel(YearMonth.now().minusMonths(HomeFragment.SKY_FLOOR_MONTHS)),
                label.getText().toString());
        assertFalse("the floor is where the walking stops", prev.isEnabled());

        for (int i = 0; i < HomeFragment.SKY_FLOOR_MONTHS; i++) {
            next.performClick();
            idle();
        }
        assertEquals(Fmt.monthLabel(YearMonth.now()), label.getText().toString());
        assertFalse(next.isEnabled());
    }
}
