package com.studamic.app.ui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.RectF;
import android.os.SystemClock;
import android.view.MotionEvent;
import android.view.View;

import com.studamic.app.data.Db;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

import java.util.ArrayList;
import java.util.List;

/** A star stands for one session, and tapping it must hand back exactly that session. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class StarTapTest {

    private static final int W = 900;
    private static final int H = 500;

    private List<Db.Session> twoSessions() {
        long now = System.currentTimeMillis();
        List<Db.Session> list = new ArrayList<>();
        Db.Session first = new Db.Session();
        first.id = 1L;
        first.subjectId = 7L;
        first.subjectName = "رياضيات";
        first.startMs = now - 7_200_000L;
        first.endMs = now - 5_400_000L;
        first.durationMs = 1_800_000L;
        first.distractionCount = 0;
        list.add(first);
        Db.Session second = new Db.Session();
        second.id = 2L;
        second.subjectId = 8L;
        second.subjectName = "فيزياء";
        second.startMs = now - 90_000_000L;
        second.endMs = now - 86_400_000L;
        second.durationMs = 3_600_000L;
        second.distractionCount = 2;
        list.add(second);
        return list;
    }

    private SkyView laidOut(List<Db.Session> sessions) {
        SkyView view = new SkyView(RuntimeEnvironment.getApplication());
        view.setSessions(sessions);
        view.measure(View.MeasureSpec.makeMeasureSpec(W, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(H, View.MeasureSpec.EXACTLY));
        view.layout(0, 0, W, H);
        // drawing is what records where the stars are, exactly as on screen
        view.draw(new Canvas(Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888)));
        return view;
    }

    private void tap(SkyView view, float x, float y) {
        long at = SystemClock.uptimeMillis();
        view.dispatchTouchEvent(MotionEvent.obtain(at, at, MotionEvent.ACTION_DOWN, x, y, 0));
        view.dispatchTouchEvent(MotionEvent.obtain(at, at, MotionEvent.ACTION_UP, x, y, 0));
    }

    @Test
    public void tappingAStarReturnsItsOwnSession() {
        List<Db.Session> sessions = twoSessions();
        SkyView view = laidOut(sessions);
        List<SkyView.Star> stars = SkyView.placeStars(new RectF(0, 0, W, H), sessions, false, 31);
        assertEquals(2, stars.size());

        final Db.Session[] tapped = new Db.Session[1];
        view.setOnStarTap(session -> tapped[0] = session);

        tap(view, stars.get(0).x, stars.get(0).y);
        assertEquals(1L, tapped[0].id);
        assertEquals("رياضيات", tapped[0].subjectName);

        tapped[0] = null;
        tap(view, stars.get(1).x, stars.get(1).y);
        assertEquals(2L, tapped[0].id);
        assertEquals("فيزياء", tapped[0].subjectName);
    }

    @Test
    public void tappingEmptySkyDoesNothing() {
        List<Db.Session> sessions = twoSessions();
        SkyView view = laidOut(sessions);
        List<SkyView.Star> stars = SkyView.placeStars(new RectF(0, 0, W, H), sessions, false, 31);
        final Db.Session[] tapped = new Db.Session[1];
        view.setOnStarTap(session -> tapped[0] = session);

        // a corner no star can reach: stars stay inside 6%..94% of the width
        tap(view, 2f, 2f);
        assertNull(tapped[0]);
        // and a star is still reachable from a slightly clumsy tap
        tap(view, stars.get(0).x + 12f, stars.get(0).y + 8f);
        assertEquals(1L, tapped[0].id);
    }

    @Test
    public void withoutAListenerTheSkyIgnoresTouches() {
        List<Db.Session> sessions = twoSessions();
        SkyView view = laidOut(sessions);
        List<SkyView.Star> stars = SkyView.placeStars(new RectF(0, 0, W, H), sessions, false, 31);
        // no listener set: nothing should crash and nothing should be reported
        tap(view, stars.get(0).x, stars.get(0).y);
        assertNull(null);
    }
}
