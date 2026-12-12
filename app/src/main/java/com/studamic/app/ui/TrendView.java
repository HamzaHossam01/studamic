package com.studamic.app.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.util.AttributeSet;
import android.view.View;

import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;

import com.studamic.app.R;

import java.util.ArrayList;
import java.util.List;

/** A line of study time per period, with the average drawn across it. */
public class TrendView extends View {

    private final Paint linePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint averagePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint dotPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    private List<Long> values = new ArrayList<>();
    private final Path path = new Path();

    public TrendView(Context context) {
        super(context);
        init();
    }

    public TrendView(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        init();
    }

    public TrendView(Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        init();
    }

    private void init() {
        float density = getResources().getDisplayMetrics().density;
        linePaint.setColor(ContextCompat.getColor(getContext(), R.color.brand));
        linePaint.setStyle(Paint.Style.STROKE);
        linePaint.setStrokeWidth(density * 2f);
        linePaint.setStrokeJoin(Paint.Join.ROUND);
        linePaint.setStrokeCap(Paint.Cap.ROUND);
        fillPaint.setColor(ContextCompat.getColor(getContext(), R.color.brand));
        fillPaint.setAlpha(38);
        fillPaint.setStyle(Paint.Style.FILL);
        averagePaint.setColor(ContextCompat.getColor(getContext(), R.color.text_secondary));
        averagePaint.setStyle(Paint.Style.STROKE);
        averagePaint.setStrokeWidth(density);
        averagePaint.setPathEffect(new android.graphics.DashPathEffect(
                new float[]{density * 4f, density * 4f}, 0f));
        dotPaint.setColor(ContextCompat.getColor(getContext(), R.color.accent_soft));
        dotPaint.setStyle(Paint.Style.FILL);
    }

    public void setValues(List<Long> list) {
        values = list == null ? new ArrayList<>() : list;
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        if (values.isEmpty()) {
            return;
        }
        float pad = getResources().getDisplayMetrics().density * 6f;
        float w = getWidth() - pad * 2f;
        float h = getHeight() - pad * 2f;
        long max = 1L;
        long sum = 0L;
        for (Long v : values) {
            long value = v == null ? 0L : v;
            max = Math.max(max, value);
            sum += value;
        }
        float step = values.size() > 1 ? w / (values.size() - 1) : 0f;

        path.reset();
        for (int i = 0; i < values.size(); i++) {
            long v = values.get(i) == null ? 0L : values.get(i);
            float x = pad + step * i;
            float y = pad + h - (h * v / (float) max);
            if (i == 0) {
                path.moveTo(x, y);
            } else {
                path.lineTo(x, y);
            }
        }
        Path area = new Path(path);
        area.lineTo(pad + step * (values.size() - 1), pad + h);
        area.lineTo(pad, pad + h);
        area.close();
        canvas.drawPath(area, fillPaint);
        canvas.drawPath(path, linePaint);

        for (int i = 0; i < values.size(); i++) {
            long v = values.get(i) == null ? 0L : values.get(i);
            if (v <= 0L) {
                continue;
            }
            float x = pad + step * i;
            float y = pad + h - (h * v / (float) max);
            canvas.drawCircle(x, y, getResources().getDisplayMetrics().density * 2.4f, dotPaint);
        }

        long average = sum / Math.max(1, values.size());
        float avgY = pad + h - (h * average / (float) max);
        canvas.drawLine(pad, avgY, pad + w, avgY, averagePaint);
    }
}
