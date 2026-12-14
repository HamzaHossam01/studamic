package com.studamic.app;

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
        MainActivity a = Robolectric.buildActivity(MainActivity.class).setup().get();
        shadowOf(Looper.getMainLooper()).idle();
        View decor = a.getWindow().getDecorView();
        decor.measure(View.MeasureSpec.makeMeasureSpec(1170, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(2532, View.MeasureSpec.EXACTLY));
        decor.layout(0, 0, 1170, 2532);
        System.out.println("PROBE activity layoutDirection=" + a.getWindow().getDecorView().getLayoutDirection()
                + " (RTL=" + View.LAYOUT_DIRECTION_RTL + ")");
        System.out.println("PROBE config=" + a.getResources().getConfiguration().getLayoutDirection());
        a.findViewById(R.id.nav_planner).performClick();
        shadowOf(Looper.getMainLooper()).idle();
        shadowOf(Looper.getMainLooper()).idle();
        decor.measure(View.MeasureSpec.makeMeasureSpec(1170, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(2532, View.MeasureSpec.EXACTLY));
        decor.layout(0, 0, 1170, 2532);
        View prev = a.findViewById(R.id.day_prev);
        View next = a.findViewById(R.id.day_next);
        System.out.println("PROBE prev x=" + (prev == null ? "null" : prev.getX() + " dir=" + prev.getLayoutDirection()));
        System.out.println("PROBE next x=" + (next == null ? "null" : next.getX() + " dir=" + next.getLayoutDirection()));
        System.out.println("PROBE prevText=[" + ((android.widget.Button) prev).getText() + "] nextText=["
                + ((android.widget.Button) next).getText() + "]");
        System.out.println("PROBE str ar=[" + a.getString(R.string.day_prev_glyph) + "][" + a.getString(R.string.day_next_glyph) + "]");
        View skyPrev = a.findViewById(R.id.home_sky_prev);
        System.out.println("PROBE skyPrev x=" + (skyPrev == null ? "null" : String.valueOf(skyPrev.getX())));
    }
}
