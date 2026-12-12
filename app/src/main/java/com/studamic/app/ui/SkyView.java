package com.studamic.app.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.view.View;

import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;

import com.studamic.app.R;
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

    private List<Db.Session> sessions = new ArrayList<>();
    private Db.Session live;
    private int brand;
    private int soft;
    private int divider;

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
        brand = ContextCompat.getColor(getContext(), R.color.brand);
        soft = ContextCompat.getColor(getContext(), R.color.accent_soft);
        divider = ContextCompat.getColor(getContext(), R.color.divider);
    }

    public void setSessions(List<Db.Session> list) {
        sessions = list == null ? new ArrayList<>() : list;
        invalidate();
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
        drawSky(canvas, new RectF(0, 0, getWidth(), getHeight()), all, brand, soft, divider);
    }

    /** Shared by the screen and the exported card so they cannot drift apart. */
    public static void drawSky(Canvas canvas, RectF area, List<Db.Session> sessions,
                               int brand, int soft, int divider) {
        // the sky itself: a faint night gradient and a horizon, so an empty sky still reads
        // as a sky instead of a black hole
        Paint backdrop = new Paint(Paint.ANTI_ALIAS_FLAG);
        backdrop.setShader(new android.graphics.LinearGradient(
                area.left, area.top, area.left, area.bottom,
                new int[]{0x14245CFF, 0x0A245CFF, 0x00000000},
                new float[]{0f, 0.55f, 1f}, android.graphics.Shader.TileMode.CLAMP));
        canvas.drawRect(area, backdrop);
        Paint horizon = new Paint(Paint.ANTI_ALIAS_FLAG);
        horizon.setStyle(Paint.Style.STROKE);
        horizon.setStrokeWidth(Math.max(1f, area.width() / 480f));
        horizon.setColor(divider);
        horizon.setAlpha(120);
        canvas.drawLine(area.left, area.bottom - horizon.getStrokeWidth(),
                area.right, area.bottom - horizon.getStrokeWidth(), horizon);

        Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
        line.setStyle(Paint.Style.STROKE);
        line.setStrokeWidth(Math.max(1f, area.width() / 480f));

        Map<LocalDate, float[]> dayAnchors = new HashMap<>();
        ZoneId zone = ZoneId.systemDefault();

        for (Db.Session session : sessions) {
            Random random = new Random(session.id * 2654435761L ^ session.startMs);
            LocalDate day = java.time.Instant.ofEpochMilli(session.startMs)
                    .atZone(zone).toLocalDate();
            // The month reads left to right like the calendar itself: every day owns a slice
            // of the width, so a line between two days never crosses the rest of the sky.
            float slot = (day.getDayOfMonth() - 0.5f) / day.lengthOfMonth();
            float x = area.left + area.width() * (0.06f + 0.88f * slot
                    + (random.nextFloat() - 0.5f) * 0.05f);
            float y = area.top + area.height() * (0.08f + random.nextFloat() * 0.84f);
            long minutes = Math.max(1L, session.durationMs / 60_000L);
            float radius = area.width() / 260f + Math.min(area.width() / 90f, minutes * area.width() / 2600f);
            boolean clean = session.distractionCount == 0;
            Paint star = new Paint(Paint.ANTI_ALIAS_FLAG);
            star.setColor(clean ? soft : brand);
            star.setAlpha(clean ? 235 : 170);
            canvas.drawCircle(x, y, radius, star);

            // a soft halo so the bright ones read at a glance
            Paint halo = new Paint(Paint.ANTI_ALIAS_FLAG);
            halo.setColor(clean ? soft : brand);
            halo.setAlpha(30);
            canvas.drawCircle(x, y, radius * 2.1f, halo);

            float[] anchor = dayAnchors.get(day);
            if (anchor == null || radius > anchor[2]) {
                dayAnchors.put(day, new float[]{x, y, radius});
            }
        }

        // the month's constellation: consecutive days joined, brighter where the streak held
        List<LocalDate> days = new ArrayList<>(dayAnchors.keySet());
        java.util.Collections.sort(days);
        for (int i = 1; i < days.size(); i++) {
            LocalDate previous = days.get(i - 1);
            LocalDate current = days.get(i);
            // Only days that follow one another join up: a gap in the streak starts a new
            // constellation, so the sky never turns into a web of lines across the whole month.
            if (!current.minusDays(1).equals(previous)) {
                continue;
            }
            float[] a = dayAnchors.get(previous);
            float[] b = dayAnchors.get(current);
            line.setColor(soft);
            line.setAlpha(110);
            canvas.drawLine(a[0], a[1], b[0], b[1], line);
        }
    }
}
