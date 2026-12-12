package com.studamic.app.ui;

import android.graphics.Typeface;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.ItemTouchHelper;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.studamic.app.R;
import com.studamic.app.data.Prefs;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Reorder the bottom bar. A row is dragged by its handle and the order is saved on drop. */
public class TabOrderActivity extends AppCompatActivity {

    private final List<String> keys = new ArrayList<>();
    private Prefs prefs;
    private Adapter adapter;

    @Override
    protected void attachBaseContext(android.content.Context base) {
        super.attachBaseContext(com.studamic.app.util.AppLocale.wrap(base));
    }

    @Override
    protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        prefs = new Prefs(this);
        keys.addAll(TabOrder.keys(prefs.tabOrder()));

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(ContextCompat.getColor(this, R.color.bg));

        root.addView(header());

        TextView hint = new TextView(this);
        hint.setText(R.string.tab_order_hint);
        hint.setTextSize(13f);
        hint.setTextColor(ContextCompat.getColor(this, R.color.text_secondary));
        int pad = dp(16);
        hint.setPadding(pad, 0, pad, dp(14));
        root.addView(hint);

        RecyclerView list = new RecyclerView(this);
        list.setLayoutManager(new LinearLayoutManager(this));
        list.setClipToPadding(false);
        list.setPadding(pad, 0, pad, dp(24));
        adapter = new Adapter();
        list.setAdapter(adapter);
        root.addView(list, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        new ItemTouchHelper(new ItemTouchHelper.SimpleCallback(
                ItemTouchHelper.UP | ItemTouchHelper.DOWN, 0) {
            @Override
            public boolean onMove(@NonNull RecyclerView rv, @NonNull RecyclerView.ViewHolder from,
                                  @NonNull RecyclerView.ViewHolder to) {
                int a = from.getBindingAdapterPosition();
                int b = to.getBindingAdapterPosition();
                if (a < 0 || b < 0) {
                    return false;
                }
                Collections.swap(keys, a, b);
                adapter.notifyItemMoved(a, b);
                return true;
            }

            @Override
            public void onSwiped(@NonNull RecyclerView.ViewHolder holder, int direction) {
            }

            @Override
            public void clearView(@NonNull RecyclerView rv, @NonNull RecyclerView.ViewHolder holder) {
                super.clearView(rv, holder);
                prefs.setTabOrder(TabOrder.join(keys));
            }
        }).attachToRecyclerView(list);

        setContentView(root);
    }

    /** The same brand row every tab opens with, so this screen reads as part of the app. */
    private View header() {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(16), dp(14), dp(16), dp(10));

        ImageView mark = new ImageView(this);
        mark.setImageResource(R.drawable.logo_mark);
        row.addView(mark, new LinearLayout.LayoutParams(dp(28), dp(28)));

        TextView title = new TextView(this, null, 0, R.style.Text_Wordmark);
        title.setText(R.string.tab_order_title);
        LinearLayout.LayoutParams params =
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        params.setMarginStart(dp(10));
        row.addView(title, params);
        return row;
    }

    private class Adapter extends RecyclerView.Adapter<Adapter.Row> {

        @NonNull
        @Override
        public Row onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            LinearLayout row = new LinearLayout(TabOrderActivity.this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setBackgroundResource(R.drawable.bg_row);
            row.setPadding(dp(14), 0, dp(16), 0);
            RecyclerView.LayoutParams params = new RecyclerView.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, dp(56));
            params.bottomMargin = dp(8);
            row.setLayoutParams(params);

            ImageView handle = new ImageView(TabOrderActivity.this);
            handle.setImageResource(R.drawable.ic_drag);
            handle.setColorFilter(ContextCompat.getColor(TabOrderActivity.this, R.color.text_secondary));
            handle.setContentDescription(getString(R.string.tab_order_handle));
            row.addView(handle, new LinearLayout.LayoutParams(dp(20), dp(20)));

            ImageView icon = new ImageView(TabOrderActivity.this);
            icon.setColorFilter(ContextCompat.getColor(TabOrderActivity.this, R.color.text_primary));
            LinearLayout.LayoutParams iconParams = new LinearLayout.LayoutParams(dp(22), dp(22));
            iconParams.setMarginStart(dp(14));
            row.addView(icon, iconParams);

            TextView label = new TextView(TabOrderActivity.this);
            label.setTextSize(15f);
            label.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
            label.setTextColor(ContextCompat.getColor(TabOrderActivity.this, R.color.text_primary));
            LinearLayout.LayoutParams labelParams =
                    new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            labelParams.setMarginStart(dp(14));
            row.addView(label, labelParams);

            return new Row(row, icon, label);
        }

        @Override
        public void onBindViewHolder(@NonNull Row holder, int position) {
            String key = keys.get(position);
            holder.icon.setImageResource(TabOrder.iconFor(key));
            holder.label.setText(TabOrder.labelFor(key));
        }

        @Override
        public int getItemCount() {
            return keys.size();
        }

        class Row extends RecyclerView.ViewHolder {
            final ImageView icon;
            final TextView label;

            Row(LinearLayout view, ImageView icon, TextView label) {
                super(view);
                this.icon = icon;
                this.label = label;
            }
        }
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
