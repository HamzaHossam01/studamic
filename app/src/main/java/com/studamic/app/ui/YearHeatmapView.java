package com.studamic.app.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.View;

import androidx.annotation.Nullable;

import java.time.LocalDate;
import java.util.Map;

/** The whole year as one grid, GitHub style. */
public class YearHeatmapView extends View {

    public interface OnDayClick {
        void onDay(LocalDate day, long totalMs);
    }

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();
    private Map<LocalDate, Long> totals;
    private int year = LocalDate.now().getYear();
    private OnDayClick listener;
    private float cell;
    private float gap;
    private int columns;

    public YearHeatmapView(Context context) {
        super(context);
    }

    public YearHeatmapView(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
    }

    public void setData(int year, Map<LocalDate, Long> totals) {
        this.year = year;
        this.totals = totals;
        invalidate();
    }

    public void setOnDayClick(OnDayClick listener) {
        this.listener = listener;
    }

    private int colorFor(long ms) {
        long hours = ms / 3600000L;
        int res;
        if (ms <= 0L) {
            res = com.studamic.app.R.color.heat_0;
        } else if (hours < 1) {
            res = com.studamic.app.R.color.heat_1;
        } else if (hours < 2) {
            res = com.studamic.app.R.color.heat_2;
        } else if (hours < 3) {
            res = com.studamic.app.R.color.heat_3;
        } else {
            res = com.studamic.app.R.color.heat_4;
        }
        return getContext().getColor(res);
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        LocalDate jan1 = LocalDate.of(year, 1, 1);
        int offset = Fmt.weekdayColumn(jan1);
        int days = jan1.lengthOfYear();
        columns = (days + offset + 6) / 7;
        gap = getResources().getDisplayMetrics().density * 2f;
        int width = MeasureSpec.getSize(widthMeasureSpec);
        cell = Math.max(gap * 2f, width / (float) columns - gap);
        int height = (int) (7 * (cell + gap) + gap);
        setMeasuredDimension(width, height);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        if (totals == null) {
            return;
        }
        LocalDate jan1 = LocalDate.of(year, 1, 1);
        int offset = Fmt.weekdayColumn(jan1);
        for (int i = 0; i < jan1.lengthOfYear(); i++) {
            LocalDate day = jan1.plusDays(i);
            int index = i + offset;
            int column = index / 7;
            int row = index % 7;
            Long total = totals.get(day);
            paint.setColor(colorFor(total == null ? 0L : total));
            float left = gap + column * (cell + gap);
            float top = gap + row * (cell + gap);
            rect.set(left, top, left + cell, top + cell);
            canvas.drawRoundRect(rect, cell * 0.2f, cell * 0.2f, paint);
        }
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        if (event.getAction() != MotionEvent.ACTION_UP || listener == null || totals == null) {
            return super.onTouchEvent(event);
        }
        int column = (int) ((event.getX() - gap) / (cell + gap));
        int row = (int) ((event.getY() - gap) / (cell + gap));
        if (column < 0 || row < 0 || row > 6) {
            return true;
        }
        LocalDate jan1 = LocalDate.of(year, 1, 1);
        int offset = Fmt.weekdayColumn(jan1);
        int index = column * 7 + row - offset;
        if (index < 0 || index >= jan1.lengthOfYear()) {
            return true;
        }
        LocalDate day = jan1.plusDays(index);
        Long total = totals.get(day);
        listener.onDay(day, total == null ? 0L : total);
        return true;
    }
}
