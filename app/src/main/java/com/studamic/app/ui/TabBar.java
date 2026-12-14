package com.studamic.app.ui;

import android.content.Context;
import android.graphics.Typeface;
import android.util.AttributeSet;
import android.view.Gravity;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;

import com.studamic.app.R;

import java.util.ArrayList;
import java.util.List;
import java.util.function.IntConsumer;

/**
 * The bottom bar. Six tabs, so it is drawn here instead of using BottomNavigationView,
 * which stops at five. Every tab gets an equal slice of the width and one line of label,
 * so nothing is cramped or cut on a 390dp screen.
 */
public class TabBar extends LinearLayout {

    private final List<Integer> ids = new ArrayList<>();
    private final List<View> tabs = new ArrayList<>();
    private IntConsumer listener;
    private int selectedId = View.NO_ID;

    public TabBar(Context context) {
        super(context);
        init();
    }

    public TabBar(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        init();
    }

    public TabBar(Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        init();
    }

    private void init() {
        setOrientation(HORIZONTAL);
        setGravity(Gravity.CENTER_VERTICAL);
        setBackgroundResource(R.drawable.bg_nav_bar);
        // the design gives the bar one hairline along its top and no shadow
        setElevation(0f);
        setPadding(dp(10), 0, dp(10), 0);
    }

    /** Called from the activity once, with the six tabs in the order they should appear. */
    public void setTabs(int[][] spec) {
        removeAllViews();
        ids.clear();
        tabs.clear();
        for (int[] tab : spec) {
            addTab(tab[0], tab[1], tab[2]);
        }
        if (selectedId != View.NO_ID) {
            setSelectedItemId(selectedId);
        }
    }

    private void addTab(int id, int iconRes, int labelRes) {
        LinearLayout item = new LinearLayout(getContext());
        item.setId(id);
        item.setOrientation(VERTICAL);
        item.setGravity(Gravity.CENTER_HORIZONTAL);
        item.setPadding(0, dp(4), 0, dp(6));
        item.setClickable(true);
        item.setFocusable(true);
        item.setBackgroundResource(selectableItemBackground());

        // the active item's dot sits above the icon, so every item reserves its room
        View dot = new View(getContext());
        dot.setBackgroundResource(R.drawable.bg_nav_dot);
        LinearLayout.LayoutParams dotParams = new LinearLayout.LayoutParams(dp(3), dp(3));
        dotParams.bottomMargin = dp(9);
        dot.setVisibility(INVISIBLE);
        item.addView(dot, dotParams);

        ImageView icon = new ImageView(getContext());
        icon.setImageResource(iconRes);
        int iconSize = dp(17);
        item.addView(icon, new LinearLayout.LayoutParams(iconSize, iconSize));

        TextView label = new TextView(getContext());
        label.setText(labelRes);
        label.setTextAppearance(getContext(), R.style.S_NavLabel);
        label.setSingleLine(true);
        label.setGravity(Gravity.CENTER);
        label.setIncludeFontPadding(false);
        LinearLayout.LayoutParams labelParams = new LinearLayout.LayoutParams(
                LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        labelParams.topMargin = dp(6);
        item.addView(label, labelParams);

        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                0, LayoutParams.WRAP_CONTENT, 1f);
        addView(item, params);

        item.setOnClickListener(v -> setSelectedItemId(id));
        ids.add(id);
        tabs.add(item);
    }

    private int selectableItemBackground() {
        android.util.TypedValue value = new android.util.TypedValue();
        getContext().getTheme().resolveAttribute(android.R.attr.selectableItemBackground,
                value, true);
        return value.resourceId;
    }

    public void setOnTabSelected(IntConsumer listener) {
        this.listener = listener;
    }

    public int getSelectedItemId() {
        return selectedId;
    }

    /** Selects a tab and tells the listener, the same way the bar behaves when tapped. */
    public void setSelectedItemId(int id) {
        int previous = selectedId;
        selectedId = id;
        for (int i = 0; i < ids.size(); i++) {
            View tab = tabs.get(i);
            boolean on = ids.get(i) == id;
            tab.setSelected(on);
            LinearLayout item = (LinearLayout) tab;
            View dot = item.getChildAt(0);
            ImageView icon = (ImageView) item.getChildAt(1);
            TextView label = (TextView) item.getChildAt(2);
            dot.setVisibility(on ? View.VISIBLE : View.INVISIBLE);
            int tint = ContextCompat.getColor(getContext(),
                    on ? R.color.ink_primary : R.color.ink_faint);
            icon.setColorFilter(tint);
            label.setTextColor(tint);
        }
        if (listener != null && previous != id) {
            listener.accept(id);
        }
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
