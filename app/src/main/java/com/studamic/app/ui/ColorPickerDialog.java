package com.studamic.app.ui;

import android.app.AlertDialog;
import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.SeekBar;

import com.studamic.app.R;

/**
 * Full colour picker for a subject: hue, saturation and brightness sliders over a live
 * preview. Cancel leaves the colour alone; "اختيار" hands the chosen colour back.
 */
public final class ColorPickerDialog {

    public interface OnColorPicked {
        void onColor(int color);
    }

    private ColorPickerDialog() {
    }

    public static void show(Context context, int initialColor, OnColorPicked onPicked) {
        if (context == null || onPicked == null) {
            return;
        }
        View content = LayoutInflater.from(context).inflate(R.layout.dialog_color_picker, null, false);
        View preview = content.findViewById(R.id.color_preview);
        SeekBar hue = content.findViewById(R.id.color_hue);
        SeekBar saturation = content.findViewById(R.id.color_saturation);
        SeekBar value = content.findViewById(R.id.color_value);

        float[] hsv = new float[3];
        Color.colorToHSV(initialColor, hsv);
        hue.setProgress(Math.round(hsv[0]));
        saturation.setProgress(Math.round(hsv[1] * 100f));
        value.setProgress(Math.round(hsv[2] * 100f));

        final int[] current = {initialColor};

        SeekBar.OnSeekBarChangeListener listener = new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar bar, int progress, boolean fromUser) {
                float h = hue.getProgress();
                float s = saturation.getProgress() / 100f;
                float v = Math.max(0.2f, value.getProgress() / 100f);
                current[0] = Color.HSVToColor(new float[]{h, s, v});
                GradientDrawable bg = new GradientDrawable();
                bg.setShape(GradientDrawable.RECTANGLE);
                bg.setCornerRadius(18f);
                bg.setColor(current[0]);
                preview.setBackground(bg);
            }

            @Override
            public void onStartTrackingTouch(SeekBar bar) {
            }

            @Override
            public void onStopTrackingTouch(SeekBar bar) {
            }
        };
        hue.setOnSeekBarChangeListener(listener);
        saturation.setOnSeekBarChangeListener(listener);
        value.setOnSeekBarChangeListener(listener);
        listener.onProgressChanged(hue, hue.getProgress(), false);

        new AlertDialog.Builder(context)
                .setTitle(R.string.color_picker_title)
                .setView(content)
                .setPositiveButton(R.string.color_picker_choose, (dialog, which) -> onPicked.onColor(current[0]))
                .setNegativeButton(R.string.cancel, null)
                .show();
    }
}
