package com.studamic.app.ui;

import static org.junit.Assert.assertTrue;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.text.Layout;
import android.text.StaticLayout;
import android.text.TextPaint;
import android.widget.TextView;

import com.studamic.app.data.Prefs;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

import java.io.File;
import java.io.FileOutputStream;

/**
 * Guards the one thing that kept breaking: the visual order of a figure and its unit. The test
 * reads the laid-out glyph positions, so a reordering bug fails the build instead of waiting to be
 * spotted on a screenshot.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, qualifiers = "w390dp-h844dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class NumberOrderTest {

    private static final long HOUR = 3_600_000L;

    private Layout layOut(String text, boolean rtl) {
        TextPaint paint = new TextPaint();
        paint.setTextSize(62f);
        paint.setAntiAlias(true);
        return StaticLayout.Builder
                .obtain(text, 0, text.length(), paint, 676)
                .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                .setTextDirection(rtl ? android.text.TextDirectionHeuristics.RTL
                        : android.text.TextDirectionHeuristics.LTR)
                .setIncludePad(false)
                .build();
    }

    private float x(Layout layout, String text, String token) {
        int at = text.indexOf(token);
        assertTrue("token missing: " + token, at >= 0);
        return layout.getPrimaryHorizontal(at);
    }

    @Test
    public void arabicReadsHoursThenMinutesRightToLeft() {
        new Prefs(RuntimeEnvironment.getApplication()).setLanguageTag("ar");
        String text = Fmt.duration(2 * HOUR + 40 * 60_000L);
        assertTrue("Arabic says it in words: " + text, text.equals("ساعتين و40 دقيقة"));
        Layout layout = layOut(text, true);
        float hours = x(layout, text, "ساعتين");
        float joiner = x(layout, text, "و");
        float figure = x(layout, text, "40");
        float minutes = x(layout, text, "دقيقة");
        // reading right to left: the hours word, then the joined figure, then the minutes word
        assertTrue("hours must sit rightmost: " + text, hours > joiner);
        assertTrue("the joined figure follows the hours: " + text, joiner > figure);
        assertTrue("the minutes word sits leftmost: " + text, figure > minutes);
    }

    @Test
    public void englishIsShortAndUnpadded() {
        new Prefs(RuntimeEnvironment.getApplication()).setLanguageTag("en");
        String text = Fmt.duration(2 * HOUR + 30 * 60_000L);
        assertTrue("English reads 2h 30m, not a clock: " + text, text.equals("2h 30m"));
        Layout layout = layOut(text, false);
        float hours = x(layout, text, "2");
        float h = x(layout, text, "h");
        float minutes = x(layout, text, "30");
        float m = x(layout, text, "m");
        assertTrue("figure before its unit: " + text, hours < h);
        assertTrue("hours before minutes: " + text, h < minutes);
        assertTrue("minutes before their unit: " + text, minutes < m);
    }

    @Test
    public void wholeHoursHaveNoMinutesTail() {
        new Prefs(RuntimeEnvironment.getApplication()).setLanguageTag("ar");
        assertTrue(Fmt.duration(4 * HOUR).equals("4 ساعات"));
        assertTrue(Fmt.duration(2 * HOUR).equals("ساعتين"));
        assertTrue(Fmt.duration(1 * HOUR).equals("ساعة"));
        new Prefs(RuntimeEnvironment.getApplication()).setLanguageTag("en");
        assertTrue(Fmt.duration(4 * HOUR).equals("4h"));
    }

    @Test
    public void renderTheFourLines() {
        TextView view = new TextView(RuntimeEnvironment.getApplication());
        view.setTextSize(31f);
        view.setPadding(40, 40, 40, 40);
        StringBuilder all = new StringBuilder();
        new Prefs(RuntimeEnvironment.getApplication()).setLanguageTag("ar");
        all.append(Fmt.duration(2 * HOUR + 40 * 60_000L)).append('\n');
        all.append(Fmt.duration(4 * HOUR)).append('\n');
        all.append(Fmt.duration(40 * 60_000L)).append('\n');
        new Prefs(RuntimeEnvironment.getApplication()).setLanguageTag("en");
        all.append(Fmt.duration(2 * HOUR + 30 * 60_000L)).append('\n');
        all.append(Fmt.duration(4 * HOUR)).append('\n');
        view.setText(all.toString());
        view.measure(android.view.View.MeasureSpec.makeMeasureSpec(676,
                        android.view.View.MeasureSpec.EXACTLY),
                android.view.View.MeasureSpec.makeMeasureSpec(600,
                        android.view.View.MeasureSpec.AT_MOST));
        view.layout(0, 0, 676, view.getMeasuredHeight());
        Bitmap bitmap = Bitmap.createBitmap(676, Math.max(1, view.getMeasuredHeight()),
                Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bitmap);
        canvas.drawColor(0xFFF7F5EF);
        view.draw(canvas);
        try (FileOutputStream stream =
                     new FileOutputStream(new File("/tmp/number-order.png"))) {
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }
}
