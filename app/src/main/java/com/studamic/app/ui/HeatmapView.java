package com.studamic.app.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.View;

import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;

import com.studamic.app.R;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.HashMap;
import java.util.Map;

/** The building grid: seven day columns, five block units each, filled from the bottom up. */
public class HeatmapView extends View {

    public interface OnDayClick {
        void onDayClick(LocalDate day, long totalMs);
    }

    private static final int ROWS = 5;
    private static final double MS_PER_BLOCK = 3600000.0;

    private final Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint outlinePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint labelPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint hoursPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();

    private LocalDate weekStart = weekStartOf(LocalDate.now());
    private Map<LocalDate, Long> totals = new HashMap<>();
    private OnDayClick listener;

    private float cellW;
    private float blockH;
    private float gap;
    private float labelH;

    public HeatmapView(Context context) {
        super(context);
        init();
    }

    public HeatmapView(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        init();
    }

    public HeatmapView(Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        init();
    }

    private void init() {
        float density = getResources().getDisplayMetrics().density;
        fillPaint.setColor(ContextCompat.getColor(getContext(), R.color.brand));
        outlinePaint.setColor(ContextCompat.getColor(getContext(), R.color.divider));
        outlinePaint.setStyle(Paint.Style.STROKE);
        outlinePaint.setStrokeWidth(density);
        labelPaint.setColor(ContextCompat.getColor(getContext(), R.color.text_secondary));
        labelPaint.setTextSize(getResources().getDisplayMetrics().scaledDensity * 10f);
        labelPaint.setTextAlign(Paint.Align.CENTER);
        hoursPaint.setTextSize(getResources().getDisplayMetrics().scaledDensity * 8f);
        hoursPaint.setTextAlign(Paint.Align.CENTER);
        hoursPaint.setTypeface(android.graphics.Typeface.create(
                android.graphics.Typeface.MONOSPACE, android.graphics.Typeface.BOLD));
        gap = density * 5f;
    }

    /** The week runs Saturday to Friday, matching the rest of the app. */
    public static LocalDate weekStartOf(LocalDate day) {
        return day.minusDays(Fmt.weekdayColumn(day));
    }

    public void setWeek(LocalDate anyDayInWeek) {
        weekStart = weekStartOf(anyDayInWeek);
        invalidate();
    }

    public void setMonth(YearMonth month) {
        setWeek(month.atDay(1));
    }

    public void setTotals(Map<LocalDate, Long> map) {
        totals = map == null ? new HashMap<>() : map;
        invalidate();
    }

    public void setOnDayClick(OnDayClick l) {
        listener = l;
    }

    private void measure() {
        float w = getWidth();
        labelH = getResources().getDisplayMetrics().scaledDensity * 18f;
        cellW = w / 7f;
        float usable = getHeight() - labelH;
        blockH = (usable - gap * (ROWS - 1)) / ROWS;
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        measure();
        float blockW = cellW - gap;
        String[] names = Fmt.weekdayHeaders();
        for (int col = 0; col < 7; col++) {
            LocalDate day = weekStart.plusDays(col);
            Long total = totals.get(day);
            long ms = total == null ? 0L : total;
            int filled = (int) Math.min(ROWS, Math.ceil(ms / MS_PER_BLOCK));
            float left = col * cellW + gap / 2f;
            for (int row = 0; row < ROWS; row++) {
                float top = (ROWS - 1 - row) * (blockH + gap);
                rect.set(left, top, left + blockW, top + blockH);
                canvas.drawRect(rect, row < filled ? fillPaint : outlinePaint);
            }
            if (ms > 0L) {
                // the day's own hours, written on the stack, so the grid can be read without guessing
                String hours = Fmt.duration(ms);
                float stackTop = (ROWS - filled) * (blockH + gap);
                float centreY = (stackTop + (ROWS - 1) * (blockH + gap) + blockH) / 2f
                        + hoursPaint.getTextSize() / 3f;
                hoursPaint.setColor(ContextCompat.getColor(getContext(),
                        filled >= 2 ? R.color.on_brand : R.color.text_primary));
                if (hoursPaint.measureText(hours) <= blockW - 2f) {
                    canvas.drawText(hours, left + blockW / 2f, centreY, hoursPaint);
                }
            }
            if (col < names.length) {
                canvas.drawText(names[col], col * cellW + cellW / 2f, getHeight() - 4f, labelPaint);
            }
        }
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        if (event.getAction() == MotionEvent.ACTION_UP && listener != null) {
            measure();
            int col = (int) (event.getX() / cellW);
            if (col >= 0 && col < 7) {
                LocalDate day = weekStart.plusDays(col);
                Long total = totals.get(day);
                listener.onDayClick(day, total == null ? 0L : total);
            }
        }
        return true;
    }
}
