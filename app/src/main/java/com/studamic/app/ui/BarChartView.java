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

    /** The number a person reads on the axis, with its unit: hours, the same word the app uses. */
    private String scaleLabel(float hours) {
        String text;
        if (hours >= 10f) {
            text = String.valueOf(Math.round(hours));
        } else {
            text = String.format(Locale.US, "%.1f", hours);
            if (text.endsWith(".0")) {
                text = text.substring(0, text.length() - 2);
            }
        }
        return text + " " + getContext().getString(R.string.stats_unit_hours);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        int n = values.length;
        if (n == 0) {
            return;
        }
        // draw inside the padding, so a bar and its label share one centre
        float w = getWidth() - getPaddingLeft() - getPaddingRight();
        float h = getHeight() - getPaddingTop() - getPaddingBottom();
        canvas.save();
        canvas.translate(getPaddingLeft(), getPaddingTop());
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
        // the top of the scale is written in the band above the rule, where no bar can reach it
        valuePaint.setTextAlign(Paint.Align.CENTER);
        canvas.drawText(scaleLabel(max), w / 2f,
                topRule - valuePaint.getTextSize() * 0.35f, valuePaint);

        float slot = w / n;
        float density = getResources().getDisplayMetrics().density;
        float barW = Math.min(density * 5f, slot * 0.34f);
        boolean rtl = getLayoutDirection() == View.LAYOUT_DIRECTION_RTL;
        float tallest = 0f;
        // one tick per day, on the exact centre of its slot, so the baseline is even and every
        // bar sits over its own weekday label
        basePaint.setAlpha(90);
        for (int i3 = 0; i3 < n; i3++) {
            float tickX = slot * i3 + slot / 2f;
            rect.set(tickX - barW / 2f, baseline - density, tickX + barW / 2f, baseline);
            canvas.drawRect(rect, basePaint);
        }
        basePaint.setAlpha(38);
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
        canvas.restore();
    }
}
