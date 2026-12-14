package com.studamic.app.ui;

import android.app.DatePickerDialog;
import android.os.Bundle;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import com.studamic.app.R;
import com.studamic.app.data.Db;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;

/** Exam countdown: how many days are left and how much of the material belongs to today. */
public class ExamsActivity extends com.studamic.app.ui.StudamicActivity {

    @Override
    protected void attachBaseContext(android.content.Context base) {
        super.attachBaseContext(com.studamic.app.util.AppLocale.wrap(base));
    }

    private LinearLayout list;
    private Db db;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        db = Db.get(this);
        int pad = dp(16);

        LinearLayout column = new LinearLayout(this);
        column.setOrientation(LinearLayout.VERTICAL);
        column.setPadding(pad, pad, pad, pad);
        column.setBackgroundColor(getColor(R.color.bg));

        Button add = new Button(this);
        add.setText(R.string.exam_add);
        add.setOnClickListener(v -> addDialog());
        column.addView(add);

        list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        column.addView(list);

        ScrollView scroll = new ScrollView(this);
        scroll.addView(column);
        setContentView(scroll);

        if (getSupportActionBar() != null) {
            getSupportActionBar().setTitle(R.string.exam_title);
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        load();
    }

    private void load() {
        list.removeAllViews();
        List<Db.Exam> exams = db.exams();
        if (exams.isEmpty()) {
            TextView empty = new TextView(this);
            empty.setText(R.string.exam_none);
            empty.setTextColor(Tok.color(R.attr.tok_ink_label));
            empty.setPadding(0, dp(16), 0, 0);
            list.addView(empty);
            return;
        }
        for (Db.Exam exam : exams) {
            list.addView(card(exam));
        }
    }

    private View card(final Db.Exam exam) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackgroundResource(R.drawable.bg_card);
        int pad = dp(16);
        card.setPadding(pad, pad, pad, pad);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(10);
        card.setLayoutParams(lp);

        TextView name = new TextView(this);
        name.setText(exam.subjectName + " · " + exam.title);
        name.setTextColor(Tok.color(R.attr.tok_ink_primary));
        name.setTextSize(16f);
        name.setTypeface(name.getTypeface(), android.graphics.Typeface.BOLD);
        card.addView(name);

        long days = daysLeft(exam.dateMs);
        TextView left = new TextView(this);
        left.setText(getString(R.string.exam_days_left, Fmt.num(days)));
        left.setTextColor(Tok.color(R.attr.tok_signal_ink));
        left.setPadding(0, dp(4), 0, 0);
        card.addView(left);

        int share = (int) Math.ceil(exam.units / (double) (days + 1));
        TextView todayShare = new TextView(this);
        todayShare.setText(getString(R.string.exam_today_share,
                Fmt.num(Math.min(exam.units, share)), Fmt.num(exam.units)));
        todayShare.setTextColor(Tok.color(R.attr.tok_ink_label));
        todayShare.setPadding(0, dp(4), 0, 0);
        card.addView(todayShare);

        card.setOnLongClickListener(v -> {
            confirmDelete(exam);
            return true;
        });
        return card;
    }

    private long daysLeft(long dateMs) {
        LocalDate examDay = Instant.ofEpochMilli(dateMs).atZone(ZoneId.systemDefault()).toLocalDate();
        long days = ChronoUnit.DAYS.between(LocalDate.now(), examDay);
        return Math.max(0L, days);
    }

    private void confirmDelete(final Db.Exam exam) {
        new AlertDialog.Builder(this)
                .setTitle(R.string.exam_delete_title)
                .setMessage(getString(R.string.exam_delete_body, exam.title))
                .setPositiveButton(R.string.delete, (d, w) -> {
                    db.deleteExam(exam.id);
                    load();
                })
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    private void addDialog() {
        final List<Db.Subject> subjects = db.subjects();
        if (subjects.isEmpty()) {
            Toast.makeText(this, R.string.timer_add_subject_hint, Toast.LENGTH_SHORT).show();
            return;
        }
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        int pad = dp(20);
        box.setPadding(pad, pad, pad, pad);

        TextView subjectLabel = new TextView(this);
        subjectLabel.setText(R.string.exam_subject);
        box.addView(subjectLabel);

        final Spinner spinner = new Spinner(this);
        List<String> names = new ArrayList<>();
        for (Db.Subject subject : subjects) {
            names.add(subject.name);
        }
        spinner.setAdapter(new ArrayAdapter<>(this,
                android.R.layout.simple_spinner_dropdown_item, names));
        box.addView(spinner);

        final EditText title = new EditText(this);
        title.setHint(R.string.exam_new);
        box.addView(title);

        final EditText units = new EditText(this);
        units.setHint(R.string.exam_units);
        units.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
        box.addView(units);

        final long[] chosen = {LocalDate.now().plusDays(7)
                .atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()};
        final Button dateButton = new Button(this);
        dateButton.setText(getString(R.string.exam_date) + ": "
                + Fmt.dateShort(Instant.ofEpochMilli(chosen[0])
                .atZone(ZoneId.systemDefault()).toLocalDate()));
        dateButton.setOnClickListener(v -> {
            LocalDate current = Instant.ofEpochMilli(chosen[0])
                    .atZone(ZoneId.systemDefault()).toLocalDate();
            new DatePickerDialog(this, (view, year, month, day) -> {
                LocalDate picked = LocalDate.of(year, month + 1, day);
                chosen[0] = picked.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli();
                dateButton.setText(getString(R.string.exam_date) + ": " + Fmt.dateShort(picked));
            }, current.getYear(), current.getMonthValue() - 1, current.getDayOfMonth()).show();
        });
        box.addView(dateButton);

        new AlertDialog.Builder(this)
                .setTitle(R.string.exam_new)
                .setView(box)
                .setPositiveButton(R.string.save, (d, w) -> {
                    int position = spinner.getSelectedItemPosition();
                    if (position < 0 || position >= subjects.size()) {
                        position = 0;
                    }
                    String label = title.getText().toString().trim();
                    if (label.isEmpty()) {
                        label = subjects.get(position).name;
                    }
                    int unitCount;
                    try {
                        unitCount = Integer.parseInt(units.getText().toString().trim());
                    } catch (NumberFormatException ignored) {
                        unitCount = 1;
                    }
                    if (unitCount < 1) {
                        unitCount = 1;
                    }
                    db.addExam(subjects.get(position).id, label, chosen[0], unitCount);
                    load();
                })
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    @Override
    public boolean onSupportNavigateUp() {
        finish();
        return true;
    }
}
