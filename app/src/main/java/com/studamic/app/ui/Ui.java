package com.studamic.app.ui;

import android.content.Context;
import android.view.View;
import android.content.res.ColorStateList;

import com.google.android.material.button.MaterialButton;
import com.studamic.app.R;

/** The one place that builds buttons in code, so they match the ones in XML. */
public final class Ui {

    private Ui() {
    }

    public static int dp(Context context, int value) {
        return Math.round(value * context.getResources().getDisplayMetrics().density);
    }

    /** The one primary button: 52dp tall, app radius, icon on the leading side, centred label. */
    public static AppButton primary(Context context, int textRes, int iconRes) {
        AppButton button = new AppButton(context, true);
        button.setText(textRes);
        if (iconRes != 0) {
            button.setIcon(iconRes);
        }
        return button;
    }

    /** Outlined variant, for the second action on a screen. */
    public static AppButton secondary(Context context, int textRes, int iconRes) {
        AppButton button = new AppButton(context, false);
        button.setText(textRes);
        if (iconRes != 0) {
            button.setIcon(iconRes);
        }
        return button;
    }

    /** Where a screen action sits: wraps its text, never a bar, 24dp clear of both edges. */
    public static android.widget.LinearLayout.LayoutParams actionParams(Context context) {
        android.widget.LinearLayout.LayoutParams params =
                new android.widget.LinearLayout.LayoutParams(
                        android.view.ViewGroup.LayoutParams.WRAP_CONTENT,
                        dp(context, 52));
        int inset = dp(context, 24);
        params.setMarginStart(inset);
        params.setMarginEnd(inset);
        params.topMargin = dp(context, 12);
        params.gravity = android.view.Gravity.CENTER_HORIZONTAL;
        return params;
    }

    /**
     * A toggle group refuses children with a custom background, so the segmented control's
     * look is applied here instead of in its style.
     */
    public static void styleSegments(
            com.google.android.material.button.MaterialButtonToggleGroup group) {
        if (group == null) {
            return;
        }
        for (int i = 0; i < group.getChildCount(); i++) {
            android.view.View child = group.getChildAt(i);
            if (!(child instanceof com.google.android.material.button.MaterialButton)) {
                continue;
            }
            com.google.android.material.button.MaterialButton button =
                    (com.google.android.material.button.MaterialButton) child;
            button.setBackgroundTintList(androidx.core.content.ContextCompat
                    .getColorStateList(button.getContext(), R.color.seg_bg));
            button.setTextColor(androidx.core.content.ContextCompat
                    .getColorStateList(button.getContext(), R.color.seg_text));
        }
    }

    private static int navBarHeightPx;

    /** The real bottom navigation height, published by MainActivity once it is measured. */
    public static void setNavBarHeight(int px) {
        navBarHeightPx = px;
    }

    /** Keeps a scrolling screen's last item clear of the app's bottom navigation and the system inset. */
    public static void padForNavBar(View scroll) {
        padBottom(scroll, true);
    }

    /** Same, for screens that have no bottom navigation of their own. */
    public static void padForSystemBar(View scroll) {
        padBottom(scroll, false);
    }

    private static void padBottom(View scroll, boolean withNav) {
        if (scroll == null) {
            return;
        }
        if (scroll instanceof androidx.recyclerview.widget.RecyclerView) {
            ((androidx.recyclerview.widget.RecyclerView) scroll).setClipToPadding(false);
        }
        final int baseLeft = scroll.getPaddingLeft();
        final int baseTop = scroll.getPaddingTop();
        final int baseRight = scroll.getPaddingRight();
        final int baseBottom = scroll.getPaddingBottom();
        androidx.core.view.ViewCompat.setOnApplyWindowInsetsListener(scroll, (view, insets) -> {
            int systemBottom = insets.getInsets(
                    androidx.core.view.WindowInsetsCompat.Type.systemBars()).bottom;
            int nav = 0;
            if (withNav) {
                nav = navBarHeightPx > 0 ? navBarHeightPx : dp(view.getContext(), 56);
            }
            view.setPadding(baseLeft, baseTop, baseRight,
                    baseBottom + systemBottom + nav + dp(view.getContext(), 16));
            return insets;
        });
        androidx.core.view.ViewCompat.requestApplyInsets(scroll);
    }
}
