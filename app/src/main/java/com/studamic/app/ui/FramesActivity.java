package com.studamic.app.ui;

import android.widget.CompoundButton;
import android.graphics.Typeface;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.studamic.app.R;
import com.studamic.app.ui.Tok;
import com.studamic.app.data.Prefs;
import com.studamic.app.cloud.Cloud;
import com.studamic.app.data.Avatar;
import com.studamic.app.util.Frames;

import java.util.ArrayList;
import java.util.List;

/** The frame gallery: every frame and what it is earned by, in one grid. */
public class FramesActivity extends com.studamic.app.ui.StudamicActivity {

    private final List<Frames.Frame> all = new ArrayList<>();
    private final List<Frames.Frame> shown = new ArrayList<>();
    private boolean onlyUnlocked;
    private TextView chipAll;
    private TextView chipOpen;
    private Frames.Progress progress;
    private boolean developer;
    private Prefs prefs;
    private Adapter adapter;
    private FramedAvatarView current;
    private TextView currentName;

    @Override
    protected void attachBaseContext(android.content.Context base) {
        super.attachBaseContext(com.studamic.app.util.AppLocale.wrap(base));
    }

    @Override
    protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        prefs = new Prefs(this);
        progress = Frames.progress(this);
        developer = Frames.isDeveloper();
        all.addAll(Frames.visible(developer));

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Tok.color(R.attr.tok_surface));
        root.addView(header());

        TextView hint = new TextView(this);
        hint.setText(R.string.frames_hint);
        hint.setTextSize(13f);
        hint.setTextColor(Tok.color(R.attr.tok_ink_label));
        int pad = dp(16);
        hint.setPadding(pad, 0, pad, dp(10));
        root.addView(hint);

        root.addView(currentCard());
        root.addView(frameVisibility());
        root.addView(filters());
        applyFilter();

        RecyclerView grid = new RecyclerView(this);
        // Reading order follows the app language: right to left in Arabic, left to right in English.
        grid.setLayoutManager(new GridLayoutManager(this, 3));
        grid.setClipToPadding(false);
        grid.setPadding(dp(10), dp(6), dp(10), dp(24));
        adapter = new Adapter();
        grid.setAdapter(adapter);
        root.addView(grid, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        setContentView(root);
        refreshCurrent();
    }

    private View header() {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(16), dp(14), dp(16), dp(8));

        ImageView mark = new ImageView(this);
        mark.setImageResource(R.drawable.logo_mark);
        row.addView(mark, new LinearLayout.LayoutParams(dp(28), dp(28)));

        TextView title = new TextView(this, null, 0, R.style.Text_Wordmark);
        title.setText(R.string.frames_title);
        LinearLayout.LayoutParams params =
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        params.setMarginStart(dp(10));
        row.addView(title, params);
        return row;
    }

    /** What is on the profile right now. */
    private View currentCard() {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.HORIZONTAL);
        card.setGravity(Gravity.CENTER_VERTICAL);
        card.setBackgroundResource(R.drawable.bg_card);
        int pad = dp(14);
        card.setPadding(pad, pad, pad, pad);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        params.setMargins(dp(16), 0, dp(16), dp(10));
        card.setLayoutParams(params);

        current = new FramedAvatarView(this);
        current.setPhotoBitmap(Avatar.load(this), new Prefs(this).profileName());
        card.addView(current, new LinearLayout.LayoutParams(dp(56), dp(56)));

        currentName = new TextView(this);
        currentName.setTextAlignment(View.TEXT_ALIGNMENT_VIEW_START);
        currentName.setTextSize(14f);
        currentName.setTypeface(Typeface.DEFAULT_BOLD);
        currentName.setTextColor(Tok.color(R.attr.tok_ink_primary));
        LinearLayout.LayoutParams nameParams =
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        nameParams.setMarginStart(dp(14));
        card.addView(currentName, nameParams);
        return card;
    }

    private void refreshCurrent() {
        String id = prefs.frameId();
        current.setFrame(id);
        Frames.Frame frame = Frames.byId(id);
        if (frame == null || Frames.NONE.equals(id)) {
            currentName.setText(R.string.frame_none);
        } else {
            currentName.setText(Frames.requirementAr(this, frame) + "\n"
                    + Frames.requirementEn(this, frame));
        }
    }

    /** Whether the group sees the frame, right under the frame he is wearing. */
    private View frameVisibility() {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setBackgroundResource(R.drawable.bg_card);
        int pad = dp(14);
        row.setPadding(pad, pad, pad, pad);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        params.setMargins(dp(16), 0, dp(16), dp(8));
        row.setLayoutParams(params);

        LinearLayout labels = new LinearLayout(this);
        labels.setOrientation(LinearLayout.VERTICAL);
        TextView ar = new TextView(this);
        ar.setText(R.string.frame_show_groups);
        ar.setTextAlignment(View.TEXT_ALIGNMENT_VIEW_START);
        ar.setTextSize(14f);
        ar.setTypeface(Typeface.DEFAULT_BOLD);
        ar.setTextColor(Tok.color(R.attr.tok_ink_primary));
        TextView en = new TextView(this);
        en.setText(R.string.frame_show_groups_en);
        en.setTextAlignment(View.TEXT_ALIGNMENT_VIEW_START);
        en.setTextSize(12f);
        en.setTextColor(Tok.color(R.attr.tok_ink_label));
        labels.addView(ar);
        labels.addView(en);
        LinearLayout.LayoutParams labelParams =
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        labelParams.setMarginEnd(dp(10));
        row.addView(labels, labelParams);

        com.studamic.app.ui.DesignToggle toggle =
                new com.studamic.app.ui.DesignToggle(this);
        toggle.setChecked(prefs.showFrame());
        toggle.setOnCheckedChangeListener((button, checked) -> {
            prefs.setShowFrame(checked);
            Cloud.setFrame(this, prefs.cloudGroup(), prefs.frameId(), checked);
        });
        row.addView(toggle, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return row;
    }

    /** الكل / المفتوح, so what he owns is one tap away. */
    private View filters() {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setPadding(dp(16), 0, dp(16), dp(6));
        chipAll = chip(R.string.frames_filter_all);
        chipOpen = chip(R.string.frames_filter_open);
        LinearLayout.LayoutParams gap =
                new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT);
        gap.setMarginEnd(dp(8));
        row.addView(chipAll, gap);
        row.addView(chipOpen, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        chipAll.setOnClickListener(v -> setFilter(false));
        chipOpen.setOnClickListener(v -> setFilter(true));
        return row;
    }

    private TextView chip(int textRes) {
        TextView view = new TextView(this);
        view.setText(textRes);
        view.setTextSize(12f);
        view.setGravity(Gravity.CENTER);
        view.setPadding(dp(14), dp(6), dp(14), dp(6));
        return view;
    }

    private void setFilter(boolean unlockedOnly) {
        onlyUnlocked = unlockedOnly;
        applyFilter();
    }

    private void applyFilter() {
        shown.clear();
        for (Frames.Frame frame : all) {
            if (!onlyUnlocked || Frames.unlocked(frame, progress)) {
                shown.add(frame);
            }
        }
        styleChips();
        if (adapter != null) {
            adapter.notifyDataSetChanged();
        }
    }

    private void styleChips() {
        if (chipAll == null) {
            return;
        }
        styleChip(chipAll, !onlyUnlocked);
        styleChip(chipOpen, onlyUnlocked);
    }

    private void styleChip(TextView view, boolean on) {
        view.setBackgroundResource(on ? R.drawable.bg_chip_on : R.drawable.bg_chip_off);
        view.setTextColor(Tok.color(this,
                on ? R.attr.tok_ink_primary : R.attr.tok_ink_label));
    }

    private class Adapter extends RecyclerView.Adapter<Adapter.Cell> {

        @NonNull
        @Override
        public Cell onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            LinearLayout cell = new LinearLayout(FramesActivity.this);
            cell.setOrientation(LinearLayout.VERTICAL);
            cell.setGravity(Gravity.CENTER_HORIZONTAL);
            cell.setPadding(dp(4), dp(10), dp(4), dp(10));
            cell.setLayoutParams(new RecyclerView.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

            FrameLayout art = new FrameLayout(FramesActivity.this);
            FramedAvatarView avatar = new FramedAvatarView(FramesActivity.this);
            avatar.setSilhouette();
            art.addView(avatar, new FrameLayout.LayoutParams(dp(64), dp(64)));
            ImageView lock = new ImageView(FramesActivity.this);
            lock.setImageResource(R.drawable.ic_lock);
            FrameLayout.LayoutParams lockParams =
                    new FrameLayout.LayoutParams(dp(18), dp(18), Gravity.BOTTOM | Gravity.END);
            art.addView(lock, lockParams);
            ImageView check = new ImageView(FramesActivity.this);
            check.setImageResource(R.drawable.ic_check_circle);
            art.addView(check, new FrameLayout.LayoutParams(dp(18), dp(18),
                    Gravity.BOTTOM | Gravity.END));
            cell.addView(art, new LinearLayout.LayoutParams(dp(68), dp(68)));

            TextView title = new TextView(FramesActivity.this);
            title.setTextSize(11f);
            title.setGravity(Gravity.CENTER);
            title.setMaxLines(2);
            title.setTextColor(Tok.color(R.attr.tok_ink_primary));
            LinearLayout.LayoutParams titleParams = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            titleParams.topMargin = dp(6);
            cell.addView(title, titleParams);

            TextView sub = new TextView(FramesActivity.this);
            sub.setTextSize(9f);
            sub.setGravity(Gravity.CENTER);
            sub.setMaxLines(2);
            sub.setTextColor(Tok.color(R.attr.tok_ink_label));
            cell.addView(sub);
            return new Cell(cell, avatar, lock, check, title, sub);
        }

        @Override
        public void onBindViewHolder(@NonNull Cell holder, int position) {
            Frames.Frame frame = shown.get(position);
            boolean open = Frames.unlocked(frame, progress);
            holder.avatar.setFrame(frame.id);
            holder.avatar.setDimmed(!open);
            holder.lock.setVisibility(open ? View.GONE : View.VISIBLE);
            holder.check.setVisibility(open ? View.VISIBLE : View.GONE);
            boolean english = com.studamic.app.util.AppLocale.languageTag(FramesActivity.this)
                    .toLowerCase(java.util.Locale.ROOT).startsWith("en");
            String requirement = english
                    ? (frame.exclusive ? getString(R.string.frame_dev_en)
                    : Frames.requirementEn(FramesActivity.this, frame))
                    : (frame.exclusive ? getString(R.string.frame_dev)
                    : Frames.requirementAr(FramesActivity.this, frame));
            String progressText = getString(R.string.frame_progress,
                    Fmt.num(progress.value(frame.rule)), Fmt.num(frame.target));
            holder.title.setText(requirement);
            // The second line only repeats the title in English, so there it carries the progress alone.
            if (!open) {
                holder.sub.setText(english ? progressText
                        : Frames.requirementEn(FramesActivity.this, frame) + "  ·  " + progressText);
            } else {
                holder.sub.setText(english ? "" : Frames.requirementEn(FramesActivity.this, frame));
            }
            holder.itemView.setOnClickListener(v -> pick(frame, open));
        }

        @Override
        public int getItemCount() {
            return shown.size();
        }

        class Cell extends RecyclerView.ViewHolder {
            final FramedAvatarView avatar;
            final ImageView lock;
            final ImageView check;
            final TextView title;
            final TextView sub;

            Cell(LinearLayout view, FramedAvatarView avatar, ImageView lock, ImageView check,
                 TextView title, TextView sub) {
                super(view);
                this.avatar = avatar;
                this.lock = lock;
                this.check = check;
                this.title = title;
                this.sub = sub;
            }
        }
    }

    private void pick(Frames.Frame frame, boolean open) {
        if (!open) {
            Toast.makeText(this, getString(R.string.frame_locked_toast,
                    Frames.requirementAr(this, frame)), Toast.LENGTH_SHORT).show();
            return;
        }
        prefs.setFrameId(frame.id);
        Cloud.setFrame(this, prefs.cloudGroup(), frame.id, prefs.showFrame());
        refreshCurrent();
        adapter.notifyDataSetChanged();
        Toast.makeText(this, R.string.frame_unlocked_toast, Toast.LENGTH_SHORT).show();
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
