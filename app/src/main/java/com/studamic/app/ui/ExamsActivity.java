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

        // An exam is a day in the calendar too. The app hands the day to the phone's own
        // calendar app and keeps no permission for it: nothing is read, nothing is written here.
        TextView toCalendar = new TextView(this);
        toCalendar.setText(R.string.exam_add_calendar);
        toCalendar.setTextColor(Tok.color(R.attr.tok_signal_ink));
        toCalendar.setTextSize(13f);
        toCalendar.setPadding(0, dp(10), 0, 0);
        toCalendar.setOnClickListener(v -> addToCalendar(exam));
        card.addView(toCalendar);

        card.setOnLongClickListener(v -> {
            confirmDelete(exam);
            return true;
        });
        return card;
    }

    /** Opens the phone's calendar on a new event for this exam, filled in but not saved. */
    private void addToCalendar(Db.Exam exam) {
        try {
            String title = exam.title == null || exam.title.trim().isEmpty()
                    ? exam.subjectName : exam.subjectName + " · " + exam.title;
            android.content.Intent intent = new android.content.Intent(
                    android.content.Intent.ACTION_INSERT);
            intent.setData(android.provider.CalendarContract.Events.CONTENT_URI);
            intent.putExtra(android.provider.CalendarContract.Events.TITLE, title);
            intent.putExtra(android.provider.CalendarContract.EXTRA_EVENT_BEGIN_TIME, exam.dateMs);
            intent.putExtra(android.provider.CalendarContract.EXTRA_EVENT_END_TIME,
                    exam.dateMs + 3_600_000L);
            intent.putExtra(android.provider.CalendarContract.Events.ALL_DAY, true);
            startActivity(intent);
        } catch (Exception failure) {
            Toast.makeText(this, R.string.exam_calendar_failed, Toast.LENGTH_SHORT).show();
        }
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
        // The dialog in the app's own clothes: bordered fields, a tappable date row and the
        // same two buttons every other sheet uses, instead of stock Material widgets.
        View box = getLayoutInflater().inflate(R.layout.dialog_exam, null);
        final Spinner spinner = box.findViewById(R.id.exam_subject_spinner);
        List<String> names = new ArrayList<>();
        for (Db.Subject subject : subjects) {
            names.add(subject.name);
        }
        spinner.setAdapter(new ArrayAdapter<>(this,
                android.R.layout.simple_spinner_dropdown_item, names));
        final EditText title = box.findViewById(R.id.exam_title_input);
        final EditText units = box.findViewById(R.id.exam_units_input);
        // A placeholder must read as a placeholder: the same label ink at half strength, so
        // an empty field never looks filled in.
        int hintInk = Tok.color(R.attr.tok_ink_label);
        hintInk = (hintInk & 0x00FFFFFF) | (0x8C << 24);
        title.setHintTextColor(hintInk);
        units.setHintTextColor(hintInk);

        final long[] chosen = {LocalDate.now().plusDays(7)
                .atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()};
        final TextView dateValue = box.findViewById(R.id.exam_date_value);
        dateValue.setText(Fmt.dateShort(Instant.ofEpochMilli(chosen[0])
                .atZone(ZoneId.systemDefault()).toLocalDate()));
        box.findViewById(R.id.exam_date_row).setOnClickListener(v -> {
            LocalDate current = Instant.ofEpochMilli(chosen[0])
                    .atZone(ZoneId.systemDefault()).toLocalDate();
            new DatePickerDialog(this, (view, year, month, day) -> {
                LocalDate picked = LocalDate.of(year, month + 1, day);
                chosen[0] = picked.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli();
                dateValue.setText(Fmt.dateShort(picked));
            }, current.getYear(), current.getMonthValue() - 1, current.getDayOfMonth()).show();
        });

        final AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle(R.string.exam_new)
                .setView(box)
                .create();

        AppButton save = Ui.primary(this, R.string.save, R.drawable.ic_check);
        AppButton cancel = Ui.secondary(this, R.string.cancel, 0);
        LinearLayout footer = new LinearLayout(this);
        footer.setOrientation(LinearLayout.HORIZONTAL);
        int gap = dp(10);
        footer.setPadding(dp(20), 0, dp(20), dp(20));
        LinearLayout.LayoutParams saveParams = new LinearLayout.LayoutParams(0, dp(52), 1f);
        saveParams.setMarginEnd(gap);
        footer.addView(save, saveParams);
        footer.addView(cancel, new LinearLayout.LayoutParams(0, dp(52), 1f));
        ((LinearLayout) box).addView(footer);

        save.setOnClickListener(v -> {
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
            dialog.dismiss();
            load();
        });
        cancel.setOnClickListener(v -> dialog.dismiss());
        dialog.show();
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
