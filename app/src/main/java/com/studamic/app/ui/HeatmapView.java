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
import com.studamic.app.ui.Tok;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.HashMap;
import java.util.Map;

/** The month as a calendar: one cell per date, tinted by the hours studied that day. */
public class HeatmapView extends View {

    public interface OnDayClick {
        void onDayClick(LocalDate day, long totalMs);
    }

    /** How many week rows the shown month needs; set when the view is measured. */
    private int rows = 6;

    private final Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint outlinePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint labelPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint ringPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint dotPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint blankPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint dayPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();

    private YearMonth month = YearMonth.from(LocalDate.now());
    /** The day the person picked, or null when the week view is showing. */
    private LocalDate selected;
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
        setClickable(true);
        blankPaint.setStyle(Paint.Style.STROKE);
        blankPaint.setStrokeWidth(Math.max(1f, getResources().getDisplayMetrics().density * 0.6f));
        ringPaint.setStyle(Paint.Style.STROKE);
        ringPaint.setStrokeWidth(Math.max(2f, getResources().getDisplayMetrics().density * 1.5f));
        float density = getResources().getDisplayMetrics().density;
        fillPaint.setColor(Tok.color(R.attr.tok_signal));
        outlinePaint.setColor(Tok.color(R.attr.tok_rule_row));
        outlinePaint.setStyle(Paint.Style.STROKE);
        outlinePaint.setStrokeWidth(density);
        labelPaint.setColor(Tok.color(R.attr.tok_ink_label));
        labelPaint.setTextSize(getResources().getDisplayMetrics().scaledDensity * 10f);
        labelPaint.setTextAlign(Paint.Align.CENTER);
        dayPaint.setColor(Tok.color(R.attr.tok_ink_secondary));
        dayPaint.setTextSize(getResources().getDisplayMetrics().scaledDensity * 10f);
        dayPaint.setTextAlign(Paint.Align.CENTER);
        gap = density * 5f;
    }

    /** The week runs Saturday to Friday, matching the rest of the app. */
    public static LocalDate weekStartOf(LocalDate day) {
        return day.minusDays(Fmt.weekdayColumn(day));
    }

    /** Shows the month this day falls in. */
    public void setWeek(LocalDate anyDayInWeek) {
        setMonth(YearMonth.from(anyDayInWeek));
    }

    /**
     * The month is kept as its own value, never worked out from a date inside the grid: the first
     * of a month can sit in the week before it, and deriving the month from that week showed the
     * previous month's grid under the next month's name.
     */
    public void setMonth(YearMonth shown) {
        if (shown == null) {
            return;
        }
        month = shown;
        invalidate();
    }

    public YearMonth month() {
        return month;
    }

    /** The picked day gets its own mark, separate from today and from the study wash. */
    public void setSelected(LocalDate day) {
        this.selected = day;
        invalidate();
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
        labelH = getResources().getDisplayMetrics().scaledDensity * 20f;
        cellW = w / 7f;
        int firstCol = Fmt.weekdayColumn(month.atDay(1));
        rows = (firstCol + month.lengthOfMonth() + 6) / 7;
        blockH = (getHeight() - labelH) / Math.max(1, rows);
    }

    /** The date under a finger, or 0 when the finger is on a header, a gap or an empty cell. */
    private int dateAt(float x, float y) {
        if (cellW <= 0f || blockH <= 0f || y < labelH) {
            return 0;
        }
        int slot = (int) (x / cellW);
        int row = (int) ((y - labelH) / blockH);
        if (slot < 0 || slot > 6 || row < 0 || row >= rows) {
            return 0;
        }
        boolean rtl = getLayoutDirection() == View.LAYOUT_DIRECTION_RTL;
        int cell = row * 7 + (rtl ? 6 - slot : slot);
        int date = cell - Fmt.weekdayColumn(month.atDay(1)) + 1;
        return date >= 1 && date <= month.lengthOfMonth() ? date : 0;
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        if (event.getAction() == MotionEvent.ACTION_UP) {
            int date = dateAt(event.getX(), event.getY());
            if (date > 0) {
                LocalDate day = month.atDay(date);
                Long total = totals.get(day);
                performClick();
                if (listener != null) {
                    listener.onDayClick(day, total == null ? 0L : total);
                }
                return true;
            }
        }
        return event.getAction() == MotionEvent.ACTION_DOWN || super.onTouchEvent(event);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        measure();
        boolean rtl = getLayoutDirection() == View.LAYOUT_DIRECTION_RTL;
        String[] names = Fmt.weekdayHeaders();
        for (int col = 0; col < names.length; col++) {
            int slot = rtl ? 6 - col : col;
            canvas.drawText(names[col], slot * cellW + cellW / 2f,
                    labelH - labelPaint.getTextSize() * 0.4f, labelPaint);
        }

        int days = month.lengthOfMonth();
        int firstCol = Fmt.weekdayColumn(month.atDay(1));
        LocalDate today = LocalDate.now();
        // every week row is a full seven cells: the days before the first of the month and after
        // the last are drawn empty, so a row never looks short and no weekday column goes missing
        for (int cell = 0; cell < rows * 7; cell++) {
            int date = cell - firstCol + 1;
            int slot = rtl ? 6 - (cell % 7) : cell % 7;
            float left = slot * cellW + gap / 2f;
            float top = labelH + (cell / 7) * blockH + gap / 2f;
            rect.set(left, top, left + cellW - gap, top + blockH - gap);
            if (date < 1 || date > days) {
                blankPaint.setColor(Tok.color(R.attr.tok_rule_row));
                canvas.drawRect(rect, blankPaint);
                continue;
            }
            LocalDate day = month.atDay(date);
            Long total = totals.get(day);
            long ms = total == null ? 0L : total;
            if (ms > 0L) {
                float hours = ms / 3600000f;
                // the accent at a light wash: a studied day is marked, never the loudest thing
                fillPaint.setAlpha((int) Math.min(120, 34 + hours * 26f));
                canvas.drawRect(rect, fillPaint);
            } else {
                canvas.drawRect(rect, outlinePaint);
            }
            boolean isToday = day.equals(today);
            boolean isPicked = selected != null && day.equals(selected);
            // the picked day wears the heaviest ring; today wears a dashed one and a dot
            if (isPicked) {
                ringPaint.setColor(Tok.color(R.attr.tok_signal));
                ringPaint.setStrokeWidth(Math.max(3f, getResources().getDisplayMetrics().density * 2f));
                canvas.drawRect(rect, ringPaint);
                ringPaint.setStrokeWidth(Math.max(2f, getResources().getDisplayMetrics().density * 1.5f));
            } else if (isToday) {
                ringPaint.setColor(Tok.color(R.attr.tok_signal));
                float dash = getResources().getDisplayMetrics().density * 3f;
                ringPaint.setPathEffect(new android.graphics.DashPathEffect(
                        new float[]{dash, dash}, 0f));
                canvas.drawRect(rect, ringPaint);
                ringPaint.setPathEffect(null);
            }
            if (isToday) {
                dotPaint.setColor(Tok.color(R.attr.tok_signal));
                float r = getResources().getDisplayMetrics().density * 1.6f;
                canvas.drawCircle(rect.centerX(), rect.bottom - r * 2.2f, r, dotPaint);
            }
            // the date itself, so the grid reads as a month and not as a shape
            if (isPicked || isToday) {
                dayPaint.setColor(Tok.color(R.attr.tok_signal));
            } else if (day.isAfter(today)) {
                dayPaint.setColor(Tok.color(R.attr.tok_ink_faint));
            } else {
                dayPaint.setColor(Tok.color(R.attr.tok_ink_secondary));
            }
            canvas.drawText(String.valueOf(date), rect.centerX(),
                    rect.centerY() + dayPaint.getTextSize() / 3f, dayPaint);
        }
    }
}
