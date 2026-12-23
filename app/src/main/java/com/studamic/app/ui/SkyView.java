package com.studamic.app.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.view.View;

import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;

import com.studamic.app.R;
import com.studamic.app.ui.Tok;
import com.studamic.app.data.Db;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * The sky: one star per session, sized by its length and brightened by focused time.
 * A thin line joins consecutive days that kept the streak. Seeded per session, so the
 * same month always draws the same sky, on screen and in the shared card.
 */
public class SkyView extends View {

    private final Paint starPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint linePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint glowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    /** One star on the sky and the session it stands for. */
    static final class Star {
        float x;
        float y;
        float radius;
        Db.Session session;
    }

    /** What to do when a star is tapped: show the session behind it. */
    public interface OnStarTap {
        void onStar(Db.Session session);
    }

    private List<Db.Session> sessions = new ArrayList<>();
    private Db.Session live;
    private OnStarTap starTap;
    private final List<Star> hits = new ArrayList<>();
    private int brand;
    private int soft;
    private int divider;
    private int daysInMonth = LocalDate.now().lengthOfMonth();

    public SkyView(Context context) {
        super(context);
        init();
    }

    public SkyView(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        init();
    }

    public SkyView(Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        init();
    }

    private void init() {
        brand = Tok.color(getContext(), R.attr.tok_signal);
        soft = Tok.color(getContext(), R.attr.tok_signal_ink);
        divider = Tok.color(getContext(), R.attr.tok_sky_border);
    }

    /** Makes the stars tappable. Nothing is tappable until this is set. */
    public void setOnStarTap(OnStarTap listener) {
        starTap = listener;
        setClickable(listener != null);
    }

    @Override
    public boolean onTouchEvent(android.view.MotionEvent event) {
        if (starTap == null) {
            return super.onTouchEvent(event);
        }
        switch (event.getActionMasked()) {
            case android.view.MotionEvent.ACTION_DOWN:
                return true;
            case android.view.MotionEvent.ACTION_UP:
                Star hit = starAt(event.getX(), event.getY());
                if (hit != null && hit.session != null) {
                    performClick();
                    starTap.onStar(hit.session);
                }
                return true;
            default:
                return super.onTouchEvent(event);
        }
    }

    @Override
    public boolean performClick() {
        super.performClick();
        return true;
    }

    /**
     * The star under the finger. A star is small, so the finger gets a generous circle around it
     * and the nearest one wins; touching empty sky does nothing.
     */
    private Star starAt(float x, float y) {
        float slop = Math.max(getResources().getDisplayMetrics().density * 20f, 1f);
        Star best = null;
        float bestDistance = Float.MAX_VALUE;
        for (Star star : hits) {
            float dx = star.x - x;
            float dy = star.y - y;
            float distance = (float) Math.sqrt(dx * dx + dy * dy);
            if (distance <= Math.max(slop, star.radius * 2.2f) && distance < bestDistance) {
                best = star;
                bestDistance = distance;
            }
        }
        return best;
    }

    /** The month on screen, so the sky draws a slot for every day of it. */
    public void setMonth(java.time.YearMonth month) {
        if (month != null) {
            daysInMonth = month.lengthOfMonth();
            invalidate();
        }
    }

    private boolean isRtl() {
        return getLayoutDirection() == android.view.View.LAYOUT_DIRECTION_RTL;
    }

    public void setSessions(List<Db.Session> list) {
        sessions = list == null ? new ArrayList<>() : list;
        invalidate();
    }

    /**
     * The stars exactly as the last draw placed them, so a test taps where the sky really put
     * them instead of recomputing the layout with its own guess at the reading direction.
     */
    List<Star> placedStars() {
        return new ArrayList<>(hits);
    }

    /** The session running right now, drawn as it grows. */
    public void setLiveSession(Db.Session session) {
        live = session;
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        List<Db.Session> all = new ArrayList<>(sessions);
        if (live != null) {
            all.add(live);
        }
        RectF area = new RectF(0, 0, getWidth(), getHeight());
        hits.clear();
        hits.addAll(placeStars(area, all, isRtl(), daysInMonth));
        drawSky(canvas, area, all, brand, soft, divider, isRtl(), daysInMonth);
    }

    /**
     * Where every star sits. Drawing and tapping both come through here, so a star is never
     * drawn somewhere other than where it can be touched.
     *
     * The month is the field: every day owns one slot across the width, day one on the reading
     * side, so a month with three evenings of study reads as a wide, mostly empty sky with a few
     * columns lit, and a busy month fills the width. Inside a day the stars climb from the
     * horizon as its hours add up, and the month's longest day reaches the top, so height is
     * hours and the width is the calendar.
     */
    static List<Star> placeStars(RectF area, List<Db.Session> sessions, boolean rtl,
                                 int daysInMonth) {
        ZoneId zone = ZoneId.systemDefault();
        int days = Math.max(1, daysInMonth);
        float slot = area.width() / days;

        Map<LocalDate, List<Db.Session>> byDay = new HashMap<>();
        for (Db.Session session : sessions) {
            LocalDate day = java.time.Instant.ofEpochMilli(session.startMs)
                    .atZone(zone).toLocalDate();
            List<Db.Session> dayList = byDay.get(day);
            if (dayList == null) {
                dayList = new ArrayList<>();
                byDay.put(day, dayList);
            }
            dayList.add(session);
        }

        long longest = 1L;
        for (List<Db.Session> dayList : byDay.values()) {
            long total = 0L;
            for (Db.Session session : dayList) {
                total += Math.max(1L, session.durationMs);
            }
            longest = Math.max(longest, total);
        }

        // A month with only a handful of sessions cannot fill the field with small dots: a
        // single evening would read as one speck in an empty box. While the sky is young the
        // few stars it has are drawn large and share the sky between them, so the first session
        // already looks like a star and every longer one visibly grows.
        boolean young = sessions.size() <= 4;
        float smallRadius = area.width() / 140f;
        float largeRadius = area.width() / 10f;

        List<Star> stars = new ArrayList<>();
        for (Map.Entry<LocalDate, List<Db.Session>> entry : byDay.entrySet()) {
            LocalDate day = entry.getKey();
            List<Db.Session> dayList = entry.getValue();
            java.util.Collections.sort(dayList, (a, b) -> Long.compare(a.startMs, b.startMs));
            float columnX = columnX(area, day.getDayOfMonth(), days, rtl);
            long climbed = 0L;
            for (Db.Session session : dayList) {
                long duration = Math.max(1L, session.durationMs);
                long minutes = Math.max(1L, duration / 60_000L);
                Random random = new Random(session.id * 2654435761L ^ session.startMs);
                // the top of this session's own step, so the last star of the longest day
                // touches the top of the sky and every other column is read against it
                float at = (climbed + duration) / (float) longest;
                climbed += duration;
                Star star = new Star();
                star.session = session;
                // A small seeded drift inside the day's own slot, so two evenings of the same
                // length never line up as a ruler, while the column stays where the day says.
                star.x = columnX + (random.nextFloat() - 0.5f) * slot * 0.5f;
                star.y = area.bottom - area.height() * (0.04f + 0.90f * Math.min(1f, at));
                if (young) {
                    float share = Math.min(1f, duration / (float) longest);
                    star.radius = smallRadius + (largeRadius - smallRadius) * share;
                    // a big star still has to sit inside the card it is drawn on
                    float lowest = star.radius + 2f;
                    float highest = area.height() - star.radius - 2f;
                    if (highest > lowest) {
                        star.y = Math.min(Math.max(star.y, lowest), highest);
                    }
                } else {
                    star.radius = area.width() / 300f
                            + Math.min(area.width() / 150f, minutes * area.width() / 4200f);
                }
                stars.add(star);
            }
        }
        return stars;
    }

    /**
     * The brand's four-point star, drawn to a given tip radius. A sky star at a small radius is
     * a speck either way, but a big one has to be the shape the app uses everywhere, not a disc.
     */
    static void starPath(Path out, float cx, float cy, float radius) {
        float k = radius / 44f;
        out.reset();
        out.moveTo(cx, cy - 44f * k);
        out.cubicTo(cx + 4.5f * k, cy - 15f * k, cx + 13f * k, cy - 5.5f * k, cx + 43f * k, cy);
        out.cubicTo(cx + 13f * k, cy + 5.5f * k, cx + 4.5f * k, cy + 15f * k, cx, cy + 44f * k);
        out.cubicTo(cx - 5f * k, cy + 15f * k, cx - 13.5f * k, cy + 5.5f * k, cx - 43f * k, cy);
        out.cubicTo(cx - 13.5f * k, cy - 5.5f * k, cx - 5f * k, cy - 15f * k, cx, cy - 44f * k);
        out.close();
    }

    /** The middle of a day's slot, counted from the reading side so Arabic starts on the right. */
    static float columnX(RectF area, int dayOfMonth, int days, boolean rtl) {
        float offset = (dayOfMonth - 0.5f) * (area.width() / days);
        return rtl ? area.right - offset : area.left + offset;
    }

    /** Shared by the screen and the exported card so they cannot drift apart. */
    public static void drawSky(Canvas canvas, RectF area, List<Db.Session> sessions,
                               int brand, int soft, int divider, boolean rtl, int daysInMonth) {
        int days = Math.max(1, daysInMonth);
        // the card itself carries the sky's surface in both modes, so the view only draws
        // what is in the sky: a horizon and the stars
        Paint horizon = new Paint(Paint.ANTI_ALIAS_FLAG);
        horizon.setStyle(Paint.Style.STROKE);
        horizon.setStrokeWidth(Math.max(1.2f, area.width() / 360f));
        horizon.setColor(divider);
        horizon.setAlpha(120);
        canvas.drawLine(area.left, area.bottom - horizon.getStrokeWidth(),
                area.right, area.bottom - horizon.getStrokeWidth(), horizon);

        // Every day of the month gets its mark on the horizon, so the width is the calendar and
        // a day without study is still a day that went by. Lit days get a longer, stronger tick.
        java.util.Set<Integer> litDays = new java.util.HashSet<>();
        ZoneId tickZone = ZoneId.systemDefault();
        for (Db.Session session : sessions) {
            litDays.add(java.time.Instant.ofEpochMilli(session.startMs)
                    .atZone(tickZone).toLocalDate().getDayOfMonth());
        }
        for (int day = 1; day <= days; day++) {
            float x = columnX(area, day, days, rtl);
            float tick = area.height() * (litDays.contains(day) ? 0.055f : 0.022f);
            horizon.setAlpha(litDays.contains(day) ? 255 : 205);
            canvas.drawLine(x, area.bottom - tick, x, area.bottom - horizon.getStrokeWidth(),
                    horizon);
        }
        horizon.setAlpha(120);

        Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
        line.setStyle(Paint.Style.STROKE);
        line.setStrokeWidth(Math.max(1f, area.width() / 480f));

        Map<LocalDate, float[]> dayAnchors = new HashMap<>();
        ZoneId zone = ZoneId.systemDefault();
        for (Star placed : placeStars(area, sessions, rtl, days)) {
            Db.Session session = placed.session;
            Paint star = new Paint(Paint.ANTI_ALIAS_FLAG);
            boolean clean = session.distractionCount == 0;
            star.setColor(clean ? soft : brand);
            star.setAlpha(clean ? 235 : 170);

            // a soft halo so the bright ones read at a glance, behind the body
            Paint halo = new Paint(Paint.ANTI_ALIAS_FLAG);
            halo.setColor(clean ? soft : brand);
            halo.setAlpha(26);
            canvas.drawCircle(placed.x, placed.y, placed.radius * 1.5f, halo);

            Path body = new Path();
            starPath(body, placed.x, placed.y, placed.radius);
            canvas.drawPath(body, star);

            LocalDate day = java.time.Instant.ofEpochMilli(session.startMs)
                    .atZone(zone).toLocalDate();
            float[] anchor = dayAnchors.get(day);
            if (anchor == null || placed.y < anchor[1]) {
                dayAnchors.put(day, new float[]{placed.x, placed.y, placed.radius});
            }
        }

        // the month's constellation: consecutive days joined, brighter where the streak held
        List<LocalDate> lit = new ArrayList<>(dayAnchors.keySet());
        java.util.Collections.sort(lit);
        for (int i = 1; i < lit.size(); i++) {
            LocalDate previous = lit.get(i - 1);
            LocalDate current = lit.get(i);
            // Only days that follow one another join up: a gap in the streak starts a new
            // constellation, so the sky never turns into a web of lines across the whole month.
            if (!current.minusDays(1).equals(previous)) {
                continue;
            }
            float[] a = dayAnchors.get(previous);
            float[] b = dayAnchors.get(current);
            line.setColor(soft);
            line.setAlpha(85);
            canvas.drawLine(a[0], a[1], b[0], b[1], line);
        }
    }
}
