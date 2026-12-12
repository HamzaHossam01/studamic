package com.studamic.app.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.view.View;

import androidx.core.content.ContextCompat;

import com.studamic.app.R;

import java.util.Locale;

/** Tiny dependency-free bar chart: one bar per day, value in hours. */
public class BarChartView extends View {

    private final Paint barPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint labelPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint valuePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint basePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();

    private float[] values = new float[0];
    private String[] labels = new String[0];
    private int barColor;
    private int labelColor;

    public BarChartView(Context context) {
        super(context);
        init();
    }

    public BarChartView(Context context, AttributeSet attrs) {
        super(context, attrs);
        init();
    }

    public BarChartView(Context context, AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        init();
    }

    private void init() {
        barColor = ContextCompat.getColor(getContext(), R.color.brand);
        labelColor = ContextCompat.getColor(getContext(), R.color.text_secondary);
        labelPaint.setTextSize(getResources().getDisplayMetrics().scaledDensity * 11f);
        labelPaint.setTextAlign(Paint.Align.CENTER);
        valuePaint.setTextSize(getResources().getDisplayMetrics().scaledDensity * 10f);
        valuePaint.setTextAlign(Paint.Align.CENTER);
        basePaint.setStrokeWidth(getResources().getDisplayMetrics().density);
    }

    public void setData(float[] values, String[] labels) {
        this.values = values == null ? new float[0] : values;
        this.labels = labels == null ? new String[0] : labels;
        invalidate();
    }

    public void setColors(int bar, int label) {
        this.barColor = bar;
        this.labelColor = label;
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        int n = values.length;
        if (n == 0) {
            return;
        }
        float w = getWidth();
        float h = getHeight();
        float labelSpace = getResources().getDisplayMetrics().scaledDensity * 18f;
        float topSpace = getResources().getDisplayMetrics().scaledDensity * 14f;
        float chartH = h - labelSpace - topSpace;

        float max = 1f;
        for (float v : values) {
            if (v > max) {
                max = v;
            }
        }

        barPaint.setColor(barColor);
        labelPaint.setColor(labelColor);
        basePaint.setColor(labelColor);
        basePaint.setAlpha(38);

        float baseline = topSpace + chartH;
        canvas.drawLine(0, baseline, w, baseline, basePaint);

        // Thin rules, no value labels: the shape of the week, nothing shouting.
        float slot = w / n;
        float density = getResources().getDisplayMetrics().density;
        float barW = Math.min(density * 5f, slot * 0.34f);
        for (int i2 = 0; i2 < n; i2++) {
            float value = values[i2];
            float cx = slot * i2 + slot / 2f;
            float barH = chartH * (value / max);
            if (value > 0f && barH < 3f) {
                barH = 3f;
            }
            if (value > 0f) {
                rect.set(cx - barW / 2f, baseline - barH, cx + barW / 2f, baseline);
                canvas.drawRect(rect, barPaint);
            }
            if (i2 < labels.length) {
                canvas.drawText(labels[i2], cx, h - 2f, labelPaint);
            }
        }
    }
}
