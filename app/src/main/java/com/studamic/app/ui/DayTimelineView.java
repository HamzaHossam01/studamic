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
import com.studamic.app.data.Db;

import java.util.ArrayList;
import java.util.List;

/** The day drawn as hours: a coloured block per session, so the day can be read at a glance. */
public class DayTimelineView extends View {

    private static final int FIRST_HOUR = 6;
    private static final int LAST_HOUR = 24;

    private final Paint gridPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint labelPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint blockPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint edgePaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    private List<Db.Session> sessions = new ArrayList<>();
    private long nowMs = System.currentTimeMillis();
    private float labelW;

    public DayTimelineView(Context context) {
        super(context);
        init();
    }

    public DayTimelineView(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        init();
    }

    public DayTimelineView(Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        init();
    }

    private void init() {
        float density = getResources().getDisplayMetrics().density;
        gridPaint.setColor(Tok.color(R.attr.tok_rule_row));
        gridPaint.setStyle(Paint.Style.STROKE);
        gridPaint.setStrokeWidth(density);
        labelPaint.setColor(Tok.color(R.attr.tok_ink_label));
        labelPaint.setTextSize(getResources().getDisplayMetrics().scaledDensity * 9f);
        labelPaint.setTextAlign(Paint.Align.RIGHT);
        blockPaint.setStyle(Paint.Style.FILL);
        labelW = getResources().getDisplayMetrics().scaledDensity * 26f;
    }

    public void setSessions(List<Db.Session> list, long nowMs) {
        sessions = list == null ? new ArrayList<>() : list;
        this.nowMs = nowMs;
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float density = getResources().getDisplayMetrics().density;
        boolean rtl = getLayoutDirection() == View.LAYOUT_DIRECTION_RTL;
        // the hour gutter sits on the reading-start side: left in English, right in Arabic
        float left = rtl ? 0f : labelW + density * 4f;
        float right = rtl ? getWidth() - labelW - density * 4f : getWidth();
        float labelX = rtl ? getWidth() - density * 4f : labelW;
        float hourH = getHeight() / (float) (LAST_HOUR - FIRST_HOUR);
        RectF block = new RectF();

        for (int hour = FIRST_HOUR; hour <= LAST_HOUR; hour++) {
            float y = (hour - FIRST_HOUR) * hourH;
            if (hour < LAST_HOUR) {
                canvas.drawLine(left, y, right, y, gridPaint);
            }
            // the label on the very first hour line would be cut off by the view's top edge
            if (hour % 3 == 0 && hour > FIRST_HOUR && hour < LAST_HOUR) {
                canvas.drawText(hour + ":00", labelX, y + labelPaint.getTextSize() / 3f, labelPaint);
            }
        }

        for (Db.Session session : sessions) {
            java.time.LocalDate day = java.time.Instant.ofEpochMilli(nowMs)
                    .atZone(java.time.ZoneId.systemDefault()).toLocalDate();
            long dayStart = day.atStartOfDay(java.time.ZoneId.systemDefault())
                    .toInstant().toEpochMilli();
            float startHour = (session.startMs - dayStart) / 3600000f;
            float endHour = (session.endMs - dayStart) / 3600000f;
            startHour = Math.max(FIRST_HOUR, Math.min(LAST_HOUR, startHour));
            endHour = Math.max(startHour, Math.min(LAST_HOUR, endHour));
            if (endHour - startHour < 0.05f) {
                endHour = Math.min(LAST_HOUR, startHour + 0.05f);
            }
            float top = (startHour - FIRST_HOUR) * hourH;
            float bottom = (endHour - FIRST_HOUR) * hourH - density;
            // a short session still gets a readable block: length shows as height, never as a hairline
            if (bottom - top < density * 3f) {
                bottom = top + density * 3f;
            }
            block.set(left, top, right, bottom);
            boolean live = nowMs >= session.startMs && nowMs < session.endMs;
            if (live) {
                blockPaint.setStyle(Paint.Style.FILL);
                blockPaint.setColor(Tok.color(getContext(), R.attr.tok_signal));
                canvas.drawRect(block, blockPaint);
            } else {
                blockPaint.setStyle(Paint.Style.FILL);
                blockPaint.setColor(session.subjectId == 0L
                        ? Tok.color(getContext(), R.attr.tok_ink_faint)
                        : session.subjectColor);
                blockPaint.setAlpha(session.subjectId == 0L ? 255 : 36);
                canvas.drawRect(block, blockPaint);
                blockPaint.setAlpha(255);
                edgePaint.setStyle(Paint.Style.STROKE);
                edgePaint.setStrokeWidth(density);
                edgePaint.setColor(Tok.color(getContext(), R.attr.tok_ink_tertiary));
                canvas.drawRect(block, edgePaint);
            }
        }
    }
}
