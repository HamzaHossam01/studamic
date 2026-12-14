package com.studamic.app.ui;

import android.os.Bundle;
import android.view.View;
import android.widget.TextView;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;

import com.studamic.app.R;
import com.studamic.app.data.Db;

import java.util.ArrayList;
import java.util.List;

/** The review queue: one card at a time, three grades, SM-2 decides when it returns. */
public class ReviewActivity extends com.studamic.app.ui.StudamicActivity {

    @Override
    protected void attachBaseContext(android.content.Context base) {
        super.attachBaseContext(com.studamic.app.util.AppLocale.wrap(base));
    }

    private final List<Db.Card> queue = new ArrayList<>();
    private int index;
    private boolean revealed;
    private long subjectId = -1L;

    private TextView counter;
    private TextView front;
    private TextView back;
    private TextView hint;
    private View again;
    private View good;
    private View easy;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_review);
        findViewById(R.id.screen_back).setOnClickListener(v -> finish());
        subjectId = getIntent().getLongExtra("subject_id", -1L);
        counter = findViewById(R.id.review_counter);
        front = findViewById(R.id.review_front);
        back = findViewById(R.id.review_back);
        hint = findViewById(R.id.review_hint);
        again = findViewById(R.id.grade_again);
        good = findViewById(R.id.grade_good);
        easy = findViewById(R.id.grade_easy);

        queue.addAll(Db.get(this).dueQueue(subjectId, 60));
        again.setOnClickListener(v -> grade(0));
        good.setOnClickListener(v -> grade(1));
        easy.setOnClickListener(v -> grade(2));
        front.setOnClickListener(v -> reveal());
        hint.setOnClickListener(v -> reveal());
        show();
    }

    private void reveal() {
        revealed = true;
        back.setVisibility(View.VISIBLE);
        hint.setVisibility(View.GONE);
    }

    private void show() {
        if (index >= queue.size()) {
            counter.setText(getString(R.string.review_done, Fmt.num(queue.size())));
            front.setText(R.string.review_done_body);
            back.setVisibility(View.GONE);
            hint.setVisibility(View.GONE);
            again.setVisibility(View.INVISIBLE);
            good.setVisibility(View.INVISIBLE);
            easy.setVisibility(View.INVISIBLE);
            return;
        }
        revealed = false;
        Db.Card card = queue.get(index);
        // one numeric run, held left to right so Arabic shows 1 / 3 and not 3 / 1
        counter.setText("\u200E" + getString(R.string.review_counter,
                Fmt.num(index + 1), Fmt.num(queue.size())) + "\u200E");
        front.setText(card.front);
        back.setText(card.back);
        back.setVisibility(View.GONE);
        hint.setVisibility(View.VISIBLE);
    }

    private void grade(int grade) {
        if (index >= queue.size()) {
            finish();
            return;
        }
        if (!revealed && grade != 0) {
            reveal();
            return;
        }
        Db.get(this).gradeCard(queue.get(index), grade);
        index++;
        show();
    }
}
