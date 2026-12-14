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
import com.studamic.app.ui.Tok;

/** The timer's ring: a thin track, filled clockwise in the signal blue as the session runs. */
public class RingProgressView extends View {

    private final Paint trackPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint arcPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF oval = new RectF();
    private float progress;

    public RingProgressView(Context context) {
        super(context);
        init();
    }

    public RingProgressView(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        init();
    }

    public RingProgressView(Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        init();
    }

    private void init() {
        float stroke = getResources().getDisplayMetrics().density * 2f;
        trackPaint.setStyle(Paint.Style.STROKE);
        trackPaint.setStrokeWidth(stroke);
        trackPaint.setColor(Tok.color(R.attr.tok_track));
        trackPaint.setStrokeCap(Paint.Cap.BUTT);
        arcPaint.setStyle(Paint.Style.STROKE);
        arcPaint.setStrokeWidth(stroke);
        arcPaint.setColor(Tok.color(R.attr.tok_signal));
        arcPaint.setStrokeCap(Paint.Cap.BUTT);
    }

    public void setProgress(float value) {
        float clamped = Math.max(0f, Math.min(1f, value));
        if (Math.abs(clamped - progress) < 0.001f) {
            return;
        }
        progress = clamped;
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float pad = arcPaint.getStrokeWidth() / 2f + 1f;
        oval.set(pad, pad, getWidth() - pad, getHeight() - pad);
        canvas.drawArc(oval, 0f, 360f, false, trackPaint);
        if (progress > 0f) {
            canvas.drawArc(oval, -90f, 360f * progress, false, arcPaint);
        }
    }
}
