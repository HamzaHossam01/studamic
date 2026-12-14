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
import com.studamic.app.ui.Tok;

/**
 * The app's one button, drawn as the design draws it: a wash of the accent inside a single
 * hairline, square corners, a centred label, and the small mark after the label in reading order.
 */
public class AppButton extends LinearLayout {

    private final ImageView icon;
    private final TextView label;
    private final boolean filled;
    private boolean quiet;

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

    /**
     * The button's text look comes from a style that reads the app's own colour tokens. A dialog
     * built on a context whose theme does not carry those tokens cannot resolve them, and that
     * threw before the dialog could show. Falling back keeps the button identical to the eye.
     */
    private void applyCtaAppearance(Context context) {
        try {
            label.setTextAppearance(context, R.style.S_Cta);
        } catch (RuntimeException e) {
            label.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 15f);
            label.setIncludeFontPadding(false);
            label.setLetterSpacing(0f);
            label.setTextColor(Tok.color(R.attr.tok_signal_on_dark));
        }
    }

    private void init(Context context, AttributeSet attrs) {
        setOrientation(HORIZONTAL);
        setGravity(Gravity.CENTER);
        setClickable(true);
        setFocusable(true);
        // The design has one button: a wash of the accent, one hairline edge, square corners,
        // and no ripple or shadow anywhere.
        setBackgroundResource(R.drawable.bg_cta);
        setElevation(0f);
        int pad = Ui.dp(context, 20);
        setPadding(pad, 0, pad, 0);
        setMinimumWidth(Ui.dp(context, 148));
        setMinimumHeight(Ui.dp(context, 52));

        applyCtaAppearance(context);
        label.setGravity(Gravity.CENTER);
        label.setSingleLine(true);
        label.setIncludeFontPadding(false);
        addView(label, new LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));

        // the mark follows the label in reading order, so it lands on the left in Arabic
        icon.setVisibility(GONE);
        LayoutParams iconParams = new LayoutParams(Ui.dp(context, 9), Ui.dp(context, 11));
        iconParams.setMarginStart(Ui.dp(context, 12));
        addView(icon, iconParams);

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
        // the quiet variant is settled last, so the style above cannot repaint it
        if (!filled) {
            applyQuiet();
        }
    }

    /** The mark's own size, for a wide mark that would be lost at the small chevron size. */
    public void setIconSize(int px) {
        LayoutParams params = (LayoutParams) icon.getLayoutParams();
        params.width = px;
        params.height = px;
        icon.setLayoutParams(params);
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
        drawable.setTint(Tok.color(quiet ? R.attr.tok_signal : R.attr.tok_signal_on_dark));
        icon.setImageDrawable(drawable);
        icon.setVisibility(VISIBLE);
    }

    /**
     * The quiet variant: no accent wash, a hairline in the ink colour and an ink label, so the
     * eye can tell the way forward from the way out when two buttons sit side by side.
     */
    public void setQuiet() {
        applyQuiet();
        if (icon.getVisibility() == VISIBLE) {
            icon.getDrawable().mutate().setTint(Tok.color(R.attr.tok_signal));
        }
    }

    private void applyQuiet() {
        quiet = true;
        setBackgroundResource(R.drawable.bg_secondary);
        label.setTextColor(Tok.color(R.attr.tok_ink_label));
    }

    /** True when this button is the quiet variant: same hairline as the primary, no wash. */
    public boolean isQuiet() {
        return quiet;
    }

    @Override
    public void setEnabled(boolean enabled) {
        super.setEnabled(enabled);
        setAlpha(enabled ? 1f : 0.5f);
    }
}
