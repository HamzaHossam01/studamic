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
import com.studamic.app.ui.Tok;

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
        barColor = Tok.color(getContext(), R.attr.tok_signal);
        labelColor = Tok.color(getContext(), R.attr.tok_ink_label);
        labelPaint.setTextSize(getResources().getDisplayMetrics().scaledDensity * 11f);
        labelPaint.setTextAlign(Paint.Align.CENTER);
        valuePaint.setTextSize(getResources().getDisplayMetrics().scaledDensity * 11f);
        valuePaint.setTextAlign(Paint.Align.CENTER);
        valuePaint.setColor(labelColor);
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

    /** The number a person reads on the axis: hours, no unit, because the section says hours. */
    private String scaleLabel(float hours) {
        if (hours >= 10f) {
            return String.valueOf(Math.round(hours));
        }
        String text = String.format(Locale.US, "%.1f", hours);
        return text.endsWith(".0") ? text.substring(0, text.length() - 2) : text;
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
        float topSpace = getResources().getDisplayMetrics().scaledDensity * 22f;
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

        boolean any = false;
        for (float v : values) {
            if (v > 0f) {
                any = true;
            }
        }

        float baseline = topSpace + chartH;
        canvas.drawLine(0, baseline, w, baseline, basePaint);
        if (!any) {
            // nothing to scale: the baseline marks alone say "no study", without inventing a top
            return;
        }
        // the top of the scale, so the tallest bar has a number to be read against
        float topRule = topSpace;
        canvas.drawLine(0, topRule, w, topRule, basePaint);
        boolean rightToLeft = getLayoutDirection() == View.LAYOUT_DIRECTION_RTL;
        valuePaint.setTextAlign(rightToLeft ? Paint.Align.LEFT : Paint.Align.RIGHT);
        // the number sits just under the top rule, inside the chart, never clipped by the view
        canvas.drawText(scaleLabel(max), rightToLeft ? 0 : w,
                topRule + valuePaint.getTextSize() * 1.1f, valuePaint);
        valuePaint.setTextAlign(Paint.Align.CENTER);

        float slot = w / n;
        float density = getResources().getDisplayMetrics().density;
        float barW = Math.min(density * 5f, slot * 0.34f);
        boolean rtl = getLayoutDirection() == View.LAYOUT_DIRECTION_RTL;
        float tallest = 0f;
        for (int i2 = 0; i2 < n; i2++) {
            int data = rtl ? n - 1 - i2 : i2;
            float value = values[data];
            float cx = slot * i2 + slot / 2f;
            float barH = chartH * (value / max);
            if (value > 0f && barH < 3f) {
                barH = 3f;
            }
            if (value > 0f) {
                rect.set(cx - barW / 2f, baseline - barH, cx + barW / 2f, baseline);
                canvas.drawRect(rect, barPaint);
                tallest = Math.max(tallest, barH);
            } else {
                // a day with no study is a day, not a hole: it gets its own mark on the baseline
                rect.set(cx - barW / 2f, baseline - density, cx + barW / 2f, baseline);
                basePaint.setAlpha(90);
                canvas.drawRect(rect, basePaint);
                basePaint.setAlpha(38);
            }
            if (data < labels.length) {
                canvas.drawText(labels[data], cx, h - 2f, labelPaint);
            }
        }
        // the value of the tallest bar, written where it can be read without a legend
        for (int i2 = 0; i2 < n; i2++) {
            int data = rtl ? n - 1 - i2 : i2;
            float value = values[data];
            if (value <= 0f) {
                continue;
            }
            float barH = Math.max(3f, chartH * (value / max));
            if (Math.abs(barH - tallest) > 0.5f) {
                continue;
            }
            // only where there is room between the bar top and the scale rule
            if (barH > chartH - valuePaint.getTextSize() * 1.2f) {
                continue;
            }
            float cx = slot * i2 + slot / 2f;
            canvas.drawText(scaleLabel(value), cx, baseline - barH - valuePaint.getTextSize() * 0.4f,
                    valuePaint);
        }
    }
}
