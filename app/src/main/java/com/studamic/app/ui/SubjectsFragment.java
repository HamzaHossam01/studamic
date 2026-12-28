package com.studamic.app.ui;

import android.app.AlertDialog;
import android.os.Bundle;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.studamic.app.R;
import com.studamic.app.ui.Tok;
import com.studamic.app.data.Db;

import java.util.ArrayList;
import java.util.List;

public class SubjectsFragment extends Fragment {

    private static final int[] PALETTE = {
            0xFF1E6BFF, 0xFF0EA5E9, 0xFF14B8A6, 0xFF22C55E,
            0xFFF59E0B, 0xFFF97316, 0xFFEF4444, 0xFF64748B
    };

    private RecyclerView list;
    private TextView empty;
    private Adapter adapter;
    private final List<Db.Subject> items = new ArrayList<>();

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        View root = inflater.inflate(R.layout.fragment_subjects, container, false);
        list = root.findViewById(R.id.subject_list);
        Ui.padForNavBar(list);
        empty = root.findViewById(R.id.subjects_empty);
        list.setLayoutManager(new LinearLayoutManager(getContext()));
        adapter = new Adapter();
        list.setAdapter(adapter);
        root.findViewById(R.id.fab_add_subject).setOnClickListener(v -> showSubjectDialog(null));
        // Reachable from the plus on the home screen too.

        return root;
    }

    @Override
    public void onResume() {
        super.onResume();
        reload();
    }

    @Override
    public void onHiddenChanged(boolean hidden) {
        super.onHiddenChanged(hidden);
        if (!hidden && isAdded() && getContext() != null) {
            reload();
        }
    }

    private void reload() {
        if (getContext() == null) {
            return;
        }
        items.clear();
        items.addAll(Db.get(getContext()).subjects());
        adapter.notifyDataSetChanged();
        empty.setVisibility(items.isEmpty() ? View.VISIBLE : View.GONE);
        list.setVisibility(items.isEmpty() ? View.GONE : View.VISIBLE);
    }

    /** Opens the add-subject dialog; called from the home screen's plus. */
    public void addSubject() {
        showSubjectDialog(null);
    }


    private void showSubjectDialog(@Nullable final Db.Subject subject) {
        if (getContext() == null) {
            return;
        }
        View content = LayoutInflater.from(getContext()).inflate(R.layout.dialog_subject, null, false);
        final EditText nameField = content.findViewById(R.id.subject_name);
        addSuggestions(content, nameField);
        final LinearLayout colorRow = content.findViewById(R.id.color_row);
        final int[] picked = {subject != null ? subject.color : PALETTE[0]};

        // سبع ألوان سريعة، والتامن زرار يفتح لوحة ألوان كاملة.
        final int quickCount = Math.min(7, PALETTE.length);
        for (int i = 0; i < quickCount; i++) {
            final int color = PALETTE[i];
            FrameLayout holder = new FrameLayout(getContext());
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            lp.setMargins(4, 4, 4, 4);
            holder.setLayoutParams(lp);
            View dot = new View(getContext());
            int size = (int) (36 * getResources().getDisplayMetrics().density);
            FrameLayout.LayoutParams dlp = new FrameLayout.LayoutParams(size, size);
            dlp.gravity = Gravity.CENTER;
            dot.setLayoutParams(dlp);
            final GradientDrawable bg = new GradientDrawable();
            bg.setShape(GradientDrawable.OVAL);
            bg.setColor(color);
            dot.setBackground(bg);
            dot.setOnClickListener(v -> picked[0] = color);
            holder.addView(dot);
            colorRow.addView(holder);
        }

        // الخانة التامنة: لون من لوحة كاملة
        FrameLayout moreHolder = new FrameLayout(getContext());
        LinearLayout.LayoutParams mlp = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        mlp.setMargins(4, 4, 4, 4);
        moreHolder.setLayoutParams(mlp);
        TextView more = new TextView(getContext());
        int msize = (int) (36 * getResources().getDisplayMetrics().density);
        FrameLayout.LayoutParams mlpInner = new FrameLayout.LayoutParams(msize, msize);
        mlpInner.gravity = Gravity.CENTER;
        more.setLayoutParams(mlpInner);
        more.setGravity(Gravity.CENTER);
        more.setText("+");
        more.setTextSize(20f);
        more.setTextColor(Tok.color(R.attr.tok_ink_primary));
        GradientDrawable moreBg = new GradientDrawable();
        moreBg.setShape(GradientDrawable.OVAL);
        moreBg.setColor(0x00000000);
        moreBg.setStroke((int) (1.5f * getResources().getDisplayMetrics().density),
                Tok.color(R.attr.tok_rule_row));
        more.setBackground(moreBg);
        more.setOnClickListener(v -> ColorPickerDialog.show(getContext(), picked[0], color -> {
            picked[0] = color;
            GradientDrawable chosen = new GradientDrawable();
            chosen.setShape(GradientDrawable.OVAL);
            chosen.setColor(color);
            chosen.setStroke((int) (1.5f * getResources().getDisplayMetrics().density),
                    Tok.color(R.attr.tok_signal_ink));
            more.setBackground(chosen);
            more.setText("");
        }));
        moreHolder.addView(more);
        colorRow.addView(moreHolder);

        if (subject != null) {
            nameField.setText(subject.name);
        }

        new AlertDialog.Builder(getContext())
                .setTitle(subject == null ? R.string.subjects_new : R.string.subjects_edit)
                .setView(content)
                .setPositiveButton(R.string.save, (dialog, which) -> {
                    String name = nameField.getText().toString().trim();
                    if (TextUtils.isEmpty(name)) {
                        Toast.makeText(getContext(), R.string.subjects_name_required, Toast.LENGTH_SHORT).show();
                        return;
                    }
                    if (subject == null) {
                        Db.get(getContext()).addSubject(name, picked[0]);
                    } else {
                        Db.get(getContext()).updateSubject(subject.id, name, picked[0]);
                    }
                    reload();
                })
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    private void showAttendanceMenu(final Db.Subject subject) {
        String[] items = {
                getString(R.string.att_present),
                getString(R.string.att_absent),
                getString(R.string.att_cancelled),
                getString(R.string.week_target_title),
                getString(R.string.cards_menu),
                getString(R.string.delete)
        };
        new AlertDialog.Builder(getContext())
                .setTitle(getString(R.string.att_menu_title, subject.name))
                .setItems(items, (dialog, which) -> {
                    String day = java.time.LocalDate.now().toString();
                    if (which == 0) {
                        Db.get(requireContext()).setAttendance(subject.id, day, Db.ATT_PRESENT);
                    } else if (which == 1) {
                        Db.get(requireContext()).setAttendance(subject.id, day, Db.ATT_ABSENT);
                    } else if (which == 2) {
                        Db.get(requireContext()).setAttendance(subject.id, day, Db.ATT_CANCELLED);
                    } else if (which == 3) {
                        showWeeklyTargetDialog(subject);
                        return;
                    } else if (which == 4) {
                        android.content.Intent intent = new android.content.Intent(getContext(),
                                com.studamic.app.ui.FlashcardsActivity.class);
                        intent.putExtra("subject_id", subject.id);
                        intent.putExtra("subject_name", subject.name);
                        startActivity(intent);
                        return;
                    } else {
                        confirmDelete(subject);
                        return;
                    }
                    reload();
                })
                .show();
    }

    /** Weekly hours target for one subject; the app splits it across the seven days. */
    private void showWeeklyTargetDialog(final Db.Subject subject) {
        if (getContext() == null) {
            return;
        }
        final android.widget.EditText input = new android.widget.EditText(getContext());
        input.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
        input.setHint(R.string.week_target_hint);
        int current = Db.get(requireContext()).weeklyMinutes(subject.id) / 60;
        if (current > 0) {
            input.setText(String.valueOf(current));
        }
        new AlertDialog.Builder(getContext())
                .setTitle(getString(R.string.week_target_for, subject.name))
                .setView(input)
                .setPositiveButton(R.string.save, (d, w) -> {
                    int hours;
                    try {
                        hours = Integer.parseInt(input.getText().toString().trim());
                    } catch (Exception e) {
                        hours = 0;
                    }
                    Db.get(requireContext()).setWeeklyMinutes(subject.id,
                            Math.max(0, Math.min(80, hours)) * 60);
                    reload();
                })
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    private void confirmDelete(final Db.Subject subject) {
        new AlertDialog.Builder(getContext())
                .setTitle(R.string.subjects_delete_title)
                .setMessage(getString(R.string.subjects_delete_body, subject.name))
                .setPositiveButton(R.string.delete, (dialog, which) -> {
                    Db.get(getContext()).deleteSubject(subject.id);
                    reload();
                })
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    private class Adapter extends RecyclerView.Adapter<Adapter.Holder> {

        class Holder extends RecyclerView.ViewHolder {
            final TextView name;
            final View dot;
            final TextView hours;
            final TextView badges;

            Holder(View itemView) {
                super(itemView);
                name = itemView.findViewById(R.id.subject_row_name);
                dot = itemView.findViewById(R.id.subject_row_dot);
                hours = itemView.findViewById(R.id.subject_row_hours);
                badges = itemView.findViewById(R.id.subject_badges);
            }
        }

        @NonNull
        @Override
        public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View v = LayoutInflater.from(parent.getContext())
                    .inflate(R.layout.item_subject, parent, false);
            return new Holder(v);
        }

        @Override
        public void onBindViewHolder(@NonNull Holder holder, int position) {
            final Db.Subject s = items.get(position);
            holder.name.setText(s.name);
            GradientDrawable bg = new GradientDrawable();
            bg.setShape(GradientDrawable.OVAL);
            bg.setColor(android.graphics.Color.TRANSPARENT);
            bg.setStroke(Math.round(2f * holder.dot.getResources().getDisplayMetrics().density),
                    s.color);
            holder.dot.setBackground(bg);
            long total = 0L;
            for (java.util.Map.Entry<String, Long> e :
                    Db.get(requireContext()).perSubjectBetween(0L, System.currentTimeMillis()).entrySet()) {
                if (e.getKey().equals(s.name)) {
                    total = e.getValue();
                }
            }
            holder.hours.setText(getString(R.string.subjects_total, Fmt.duration(total)));
            if (holder.badges != null) {
                String marks = BadgeMarks.text(requireContext(), total);
                holder.badges.setText(marks);
                holder.badges.setVisibility(marks.isEmpty() ? View.GONE : View.VISIBLE);
            }
            int[] att = Db.get(requireContext()).attendanceCounts(s.id);
            int marked = att[0] + att[1];
            if (marked > 0) {
                int pct = Math.round(att[0] * 100f / marked);
                String line = getString(R.string.att_percent, Fmt.num(pct));
                if (pct < new com.studamic.app.data.Prefs(requireContext()).attendanceThreshold()) {
                    line = line + " · " + getString(R.string.att_below, Fmt.num(pct));
                }
                holder.hours.setText(holder.hours.getText() + " · " + line);
            }
            holder.itemView.setOnClickListener(v -> showSubjectDialog(s));
            holder.itemView.setOnLongClickListener(v -> {
                showAttendanceMenu(s);
                return true;
            });
        }

        @Override
        public int getItemCount() {
            return items.size();
        }
    }

    /** School subjects for a school student, university ones for a university student. */
    private void addSuggestions(View content, EditText nameField) {
        if (getContext() == null || !(content instanceof LinearLayout)) {
            return;
        }
        int type = new com.studamic.app.data.Prefs(getContext()).studentType();
        // each type gets suggestions that fit it; the focus type studies in bursts, not in courses
        String[] names = getResources().getStringArray(type == 1
                ? R.array.subject_suggestions_university
                : type == 2 ? R.array.subject_suggestions_focus
                : R.array.subject_suggestions_school);
        android.widget.HorizontalScrollView scroller = new android.widget.HorizontalScrollView(getContext());
        scroller.setHorizontalScrollBarEnabled(false);
        LinearLayout row = new LinearLayout(getContext());
        row.setOrientation(LinearLayout.HORIZONTAL);
        int pad = Math.round(10 * getResources().getDisplayMetrics().density);
        row.setPadding(0, pad, 0, 0);
        for (String name : names) {
            TextView chip = new TextView(getContext());
            chip.setText(name);
            chip.setTextSize(13f);
            chip.setTextColor(Tok.color(R.attr.tok_ink_primary));
            chip.setBackgroundResource(R.drawable.bg_chip);
            int hp = Math.round(14 * getResources().getDisplayMetrics().density);
            int vp = Math.round(8 * getResources().getDisplayMetrics().density);
            chip.setPadding(hp, vp, hp, vp);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT);
            lp.setMarginEnd(Math.round(8 * getResources().getDisplayMetrics().density));
            chip.setLayoutParams(lp);
            chip.setOnClickListener(v -> nameField.setText(name));
            row.addView(chip);
        }
        scroller.addView(row);
        LinearLayout parent = (LinearLayout) content;
        parent.addView(scroller, parent.indexOfChild(nameField) + 1);
    }
}
