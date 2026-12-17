package com.studamic.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import static org.robolectric.Shadows.shadowOf;

import android.os.Looper;
import android.view.View;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, qualifiers = "ar-w390dp-h844dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class DirProbe {

    @Test
    public void directions() {
        MainActivity activity = Robolectric.buildActivity(MainActivity.class).setup().get();
        shadowOf(Looper.getMainLooper()).idle();
        View decor = activity.getWindow().getDecorView();
        decor.measure(View.MeasureSpec.makeMeasureSpec(1170, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(2532, View.MeasureSpec.EXACTLY));
        decor.layout(0, 0, 1170, 2532);
        assertEquals("Arabic content must be laid out right-to-left",
                View.LAYOUT_DIRECTION_RTL, decor.getLayoutDirection());

        activity.findViewById(R.id.nav_planner).performClick();
        shadowOf(Looper.getMainLooper()).idle();
        shadowOf(Looper.getMainLooper()).idle();
        decor.measure(View.MeasureSpec.makeMeasureSpec(1170, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(2532, View.MeasureSpec.EXACTLY));
        decor.layout(0, 0, 1170, 2532);

        View previous = activity.findViewById(R.id.day_prev);
        View next = activity.findViewById(R.id.day_next);
        assertNotNull("the previous-day control must be present", previous);
        assertNotNull("the next-day control must be present", next);
        assertEquals("previous-day control keeps its semantic label",
                activity.getString(R.string.day_prev_desc), String.valueOf(previous.getContentDescription()));
        assertEquals("next-day control keeps its semantic label",
                activity.getString(R.string.day_next_desc), String.valueOf(next.getContentDescription()));
        assertEquals(View.LAYOUT_DIRECTION_RTL, previous.getLayoutDirection());
        assertEquals(View.LAYOUT_DIRECTION_RTL, next.getLayoutDirection());
        assertTrue("previous day belongs on the right in Arabic",
                previous.getX() > next.getX());
    }
}
