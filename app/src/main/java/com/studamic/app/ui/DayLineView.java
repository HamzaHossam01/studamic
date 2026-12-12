package com.studamic.app.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.View;

import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;

import com.studamic.app.R;

import java.util.ArrayList;
import java.util.List;

/** The day as one ruler: studied spans filled, a marker for now, a tick per session. */
public class DayLineView extends View {

    private static final long DAY_MS = 86_400_000L;

    private final Paint trackPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint tickPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint nowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    private final List<long[]> spans = new ArrayList<>();
    private long dayStartMs;
    private long nowMs;

    public DayLineView(Context context) {
        super(context);
        init();
    }

    public DayLineView(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        init();
    }

    public DayLineView(Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        init();
    }

    private void init() {
        float density = getResources().getDisplayMetrics().density;
        trackPaint.setColor(ContextCompat.getColor(getContext(), R.color.divider));
        trackPaint.setStrokeWidth(density * 3f);
        trackPaint.setStrokeCap(Paint.Cap.ROUND);
        fillPaint.setColor(ContextCompat.getColor(getContext(), R.color.brand));
        fillPaint.setStrokeWidth(density * 3f);
        fillPaint.setStrokeCap(Paint.Cap.ROUND);
        tickPaint.setColor(ContextCompat.getColor(getContext(), R.color.accent_soft));
        tickPaint.setStrokeWidth(density);
        nowPaint.setColor(ContextCompat.getColor(getContext(), R.color.text_primary));
        nowPaint.setStrokeWidth(density * 1.5f);
    }

    /** Sessions of the day, as start/end pairs, plus the clock right now. */
    public void setDay(long dayStart, List<long[]> daySessions, long now) {
        dayStartMs = dayStart;
        nowMs = now;
        spans.clear();
        if (daySessions != null) {
            spans.addAll(daySessions);
        }
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float w = getWidth();
        float mid = getHeight() / 2f;
        float pad = getResources().getDisplayMetrics().density * 2f;
        float left = pad;
        float right = w - pad;

        canvas.drawLine(left, mid, right, mid, trackPaint);

        for (long[] span : spans) {
            float from = fraction(span[0]);
            float to = fraction(span[1]);
            if (to < from) {
                float t = from;
                from = to;
                to = t;
            }
            if (to - from < 0.002f) {
                to = from + 0.002f;
            }
            canvas.drawLine(left + (right - left) * from, mid,
                    left + (right - left) * to, mid, fillPaint);
        }

        float tickTop = mid - getResources().getDisplayMetrics().density * 6f;
        for (long[] span : spans) {
            float x = left + (right - left) * fraction(span[0]);
            canvas.drawLine(x, tickTop, x, tickTop + getResources().getDisplayMetrics().density * 5f,
                    tickPaint);
        }

        if (nowMs >= dayStartMs && nowMs <= dayStartMs + DAY_MS) {
            float x = left + (right - left) * fraction(nowMs);
            canvas.drawLine(x, mid - getResources().getDisplayMetrics().density * 7f,
                    x, mid + getResources().getDisplayMetrics().density * 7f, nowPaint);
        }
    }

    private float fraction(long ms) {
        float f = (ms - dayStartMs) / (float) DAY_MS;
        return Math.max(0f, Math.min(1f, f));
    }

    // Display only: never eat touches. Returning true here swallowed the vertical
    // drag that starts on the day line, so the planner page would not scroll and
    // only the marker appeared to move.
    @Override
    public boolean onTouchEvent(MotionEvent event) {
        return false;
    }

    @Override
    public boolean performClick() {
        super.performClick();
        return true;
    }
}
