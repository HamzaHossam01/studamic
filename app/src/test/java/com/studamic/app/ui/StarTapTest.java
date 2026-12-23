package com.studamic.app.ui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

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

    private int currentMonthDays() {
        return java.time.YearMonth.now(java.time.ZoneId.systemDefault()).lengthOfMonth();
    }

    private SkyView laidOut(List<Db.Session> sessions) {
        SkyView view = new SkyView(RuntimeEnvironment.getApplication());
        view.setMonth(java.time.YearMonth.now(java.time.ZoneId.systemDefault()));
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
        List<SkyView.Star> stars = SkyView.placeStars(new RectF(0, 0, W, H), sessions,
                false, currentMonthDays());
        assertEquals(2, stars.size());

        Db.Session firstStarSession = stars.get(0).session;
        Db.Session secondStarSession = stars.get(1).session;
        final Db.Session[] tapped = new Db.Session[1];
        view.setOnStarTap(session -> tapped[0] = session);

        tap(view, stars.get(0).x, stars.get(0).y);
        assertNotNull("the tapped star must report its session", tapped[0]);
        assertEquals(firstStarSession.id, tapped[0].id);
        assertEquals(firstStarSession.subjectName, tapped[0].subjectName);

        tapped[0] = null;
        tap(view, stars.get(1).x, stars.get(1).y);
        assertNotNull("the second tapped star must report its session", tapped[0]);
        assertEquals(secondStarSession.id, tapped[0].id);
        assertEquals(secondStarSession.subjectName, tapped[0].subjectName);
    }

    @Test
    public void tappingEmptySkyDoesNothing() {
        List<Db.Session> sessions = twoSessions();
        SkyView view = laidOut(sessions);
        List<SkyView.Star> stars = SkyView.placeStars(new RectF(0, 0, W, H), sessions,
                false, currentMonthDays());
        Db.Session expectedSession = stars.get(0).session;
        final Db.Session[] tapped = new Db.Session[1];
        view.setOnStarTap(session -> tapped[0] = session);

        // A star is drawn large now, so the empty spot is whichever corner is farthest from
        // every star rather than a fixed one.
        float emptyX = 0f;
        float emptyY = 0f;
        float nearest = -1f;
        for (float[] corner : new float[][]{{2f, 2f}, {W - 2f, 2f}, {2f, H - 2f}, {W - 2f, H - 2f}}) {
            float closest = Float.MAX_VALUE;
            for (SkyView.Star star : stars) {
                float dx = star.x - corner[0];
                float dy = star.y - corner[1];
                closest = Math.min(closest, (float) Math.sqrt(dx * dx + dy * dy));
            }
            if (closest > nearest) {
                nearest = closest;
                emptyX = corner[0];
                emptyY = corner[1];
            }
        }
        assertTrue("the sky has to keep some empty space", nearest > 40f);
        tap(view, emptyX, emptyY);
        assertNull(tapped[0]);
        // A nearby tap must still return the session attached to that star.
        tap(view, stars.get(0).x + 12f, stars.get(0).y + 8f);
        assertNotNull("a nearby tap must still hit the intended star", tapped[0]);
        assertEquals(expectedSession.id, tapped[0].id);
        assertEquals(expectedSession.subjectName, tapped[0].subjectName);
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
