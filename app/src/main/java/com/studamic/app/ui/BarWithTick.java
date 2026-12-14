package com.studamic.app.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.util.AttributeSet;
import android.view.View;

import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;

import com.studamic.app.R;
import com.studamic.app.ui.Tok;

/**
 * The progress bar from the design: a 2 dp track, a 2 dp fill that grows from the start edge,
 * and a short second-hand tick at the fill's end leaning in the direction of travel.
 */
public class BarWithTick extends View {

    private final Paint track = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private int percent;

    public BarWithTick(Context context) {
        super(context);
        init();
    }

    public BarWithTick(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        init();
    }

    public BarWithTick(Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        init();
    }

    private void init() {
        track.setColor(Tok.color(R.attr.tok_track));
        fill.setColor(Tok.color(R.attr.tok_signal));
        track.setStrokeCap(Paint.Cap.BUTT);
        fill.setStrokeCap(Paint.Cap.BUTT);
    }

    /** Kept so the screens that already drive a progress bar keep working unchanged. */
    public void setProgress(int value) {
        setPercent(value);
    }

    public void setPercent(int value) {
        percent = Math.max(0, Math.min(100, value));
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float density = getResources().getDisplayMetrics().density;
        float stroke = 2f * density;
        float midY = getHeight() / 2f;
        float width = getWidth();
        track.setStrokeWidth(stroke);
        fill.setStrokeWidth(stroke);
        canvas.drawLine(0, midY, width, midY, track);

        boolean rtl = getResources().getConfiguration().getLayoutDirection()
                == View.LAYOUT_DIRECTION_RTL;
        float filled = width * percent / 100f;
        float startX = rtl ? width - filled : 0f;
        float endX = rtl ? width : filled;
        if (filled > 0f) {
            canvas.drawLine(startX, midY, endX, midY, fill);
        }

        // the tick: 1.6 x 13 dp, leaning with the fill (-9 degrees in RTL, +9 in LTR)
        float tickHeight = 13f * density / 2f;
        float lean = 9f * (rtl ? -1f : 1f);
        canvas.save();
        canvas.rotate(lean, endX, midY);
        canvas.drawLine(endX, midY - tickHeight, endX, midY + tickHeight, fill);
        canvas.restore();
    }
}
