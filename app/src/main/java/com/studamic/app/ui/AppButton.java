package com.studamic.app.ui;

import android.content.Context;
import android.content.res.TypedArray;
import android.graphics.drawable.Drawable;
import android.util.AttributeSet;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.core.content.ContextCompat;

import com.studamic.app.R;

/**
 * The app's one button. 52dp tall, app corner radius, an icon on the leading side (mirrors on a
 * right-to-left screen), a centred label, and a width that wraps the label with a sensible
 * minimum, so an action never turns into a bar across the screen.
 */
public class AppButton extends LinearLayout {

    private final ImageView icon;
    private final TextView label;
    private final boolean filled;

    public AppButton(Context context) {
        this(context, true);
    }

    public AppButton(Context context, boolean filled) {
        super(context);
        this.filled = filled;
        icon = new ImageView(context);
        label = new TextView(context);
        init(context, null);
    }

    public AppButton(Context context, AttributeSet attrs) {
        super(context, attrs);
        boolean isFilled = true;
        if (attrs != null) {
            TypedArray array = context.obtainStyledAttributes(attrs, R.styleable.AppButton);
            isFilled = array.getBoolean(R.styleable.AppButton_sbFilled, true);
            array.recycle();
        }
        this.filled = isFilled;
        icon = new ImageView(context);
        label = new TextView(context);
        init(context, attrs);
    }

    private void init(Context context, AttributeSet attrs) {
        setOrientation(HORIZONTAL);
        setGravity(Gravity.CENTER);
        setClickable(true);
        setFocusable(true);
        setBackgroundResource(filled ? R.drawable.bg_primary_button : R.drawable.bg_button_secondary);
        int pad = Ui.dp(context, 20);
        setPadding(pad, 0, pad, 0);
        setMinimumWidth(Ui.dp(context, 148));
        setMinimumHeight(Ui.dp(context, 52));

        int iconSize = Ui.dp(context, 18);
        icon.setVisibility(GONE);
        LayoutParams iconParams = new LayoutParams(iconSize, iconSize);
        iconParams.setMarginEnd(Ui.dp(context, 8));
        addView(icon, iconParams);

        label.setTextSize(15f);
        label.setGravity(Gravity.CENTER);
        label.setTextColor(ContextCompat.getColor(context,
                filled ? R.color.on_brand : R.color.accent_soft));
        addView(label, new LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));

        if (attrs != null) {
            TypedArray array = context.obtainStyledAttributes(attrs, R.styleable.AppButton);
            CharSequence text = array.getText(R.styleable.AppButton_sbText);
            int iconRes = array.getResourceId(R.styleable.AppButton_sbIcon, 0);
            array.recycle();
            if (text != null) {
                label.setText(text);
            }
            if (iconRes != 0) {
                setIcon(iconRes);
            }
        }
    }

    public void setText(CharSequence text) {
        label.setText(text);
    }

    public void setText(int textRes) {
        label.setText(textRes);
    }

    public CharSequence getText() {
        return label.getText();
    }

    /** Icon on the leading side, tinted to match the label. */
    public void setIcon(int iconRes) {
        Drawable drawable = ContextCompat.getDrawable(getContext(), iconRes);
        if (drawable == null) {
            icon.setVisibility(GONE);
            return;
        }
        drawable = drawable.mutate();
        drawable.setTint(ContextCompat.getColor(getContext(),
                filled ? R.color.on_brand : R.color.accent_soft));
        icon.setImageDrawable(drawable);
        icon.setVisibility(VISIBLE);
    }

    @Override
    public void setEnabled(boolean enabled) {
        super.setEnabled(enabled);
        setAlpha(enabled ? 1f : 0.5f);
    }
}
