package com.studamic.app.ui;

import android.content.Intent;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import com.studamic.app.R;
import com.studamic.app.data.Db;

import java.util.List;

/** Decks per subject, offline: every card lives on the device. */
public class FlashcardsActivity extends com.studamic.app.ui.StudamicActivity {

    @Override
    protected void attachBaseContext(android.content.Context base) {
        super.attachBaseContext(com.studamic.app.util.AppLocale.wrap(base));
    }

    /** The card file this deck writes, and the one it reads back. */
    private final androidx.activity.result.ActivityResultLauncher<String> exportFile =
            registerForActivityResult(new androidx.activity.result.contract.ActivityResultContracts
                    .CreateDocument("text/csv"), uri -> {
                if (uri != null) {
                    writeDeck(uri);
                }
            });

    private final androidx.activity.result.ActivityResultLauncher<String[]> importFile =
            registerForActivityResult(new androidx.activity.result.contract.ActivityResultContracts
                    .OpenDocument(), uri -> {
                if (uri != null) {
                    readDeck(uri);
                }
            });

    private LinearLayout list;
    private TextView dueLine;
    private long subjectId = -1L;
    private String subjectName = "";

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_flashcards);
        findViewById(R.id.screen_back).setOnClickListener(v -> finish());
        com.studamic.app.ui.Ui.padForSystemBar(findViewById(R.id.card_list));
        subjectId = getIntent().getLongExtra("subject_id", -1L);
        subjectName = getIntent().getStringExtra("subject_name");
        list = findViewById(R.id.card_list);
        dueLine = findViewById(R.id.cards_due_line);
        if (subjectName != null && !subjectName.isEmpty()) {
            ((TextView) findViewById(R.id.cards_title)).setText(subjectName);
        }

        findViewById(R.id.cards_review).setOnClickListener(v -> {
            if (Db.get(this).dueCards(subjectId) == 0) {
                new AlertDialog.Builder(this)
                        .setMessage(R.string.cards_none_due)
                        .setPositiveButton(R.string.ok, null)
                        .show();
                return;
            }
            Intent intent = new Intent(this, ReviewActivity.class);
            intent.putExtra("subject_id", subjectId);
            startActivity(intent);
        });
        findViewById(R.id.cards_add).setOnClickListener(v -> editCard(null));
        findViewById(R.id.cards_export).setOnClickListener(v ->
                exportFile.launch(exportName()));
        findViewById(R.id.cards_import).setOnClickListener(v ->
                importFile.launch(new String[]{"text/csv", "text/comma-separated-values",
                        "text/plain", "*/*"}));
        reload();
    }

    /** A name that says which deck it is, in a form every file manager accepts. */
    private String exportName() {
        String base = subjectName == null || subjectName.trim().isEmpty()
                ? getString(R.string.cards_title) : subjectName.trim();
        String safe = base.replaceAll("[\\\\/:*?\"<>|]", "_").trim();
        if (safe.isEmpty()) {
            safe = "cards";
        }
        return safe + ".csv";
    }

    private void writeDeck(android.net.Uri uri) {
        try {
            List<Db.Card> cards = Db.get(this).cards(subjectId);
            String body = com.studamic.app.data.CardCsv.write(cards);
            try (java.io.OutputStream out = getContentResolver().openOutputStream(uri)) {
                if (out == null) {
                    throw new java.io.IOException("no stream");
                }
                out.write(body.getBytes(java.nio.charset.StandardCharsets.UTF_8));
                out.flush();
            }
            android.widget.Toast.makeText(this,
                    getString(R.string.cards_export_done, Fmt.num(cards.size())),
                    android.widget.Toast.LENGTH_SHORT).show();
        } catch (Exception failure) {
            android.widget.Toast.makeText(this, R.string.cards_export_failed,
                    android.widget.Toast.LENGTH_LONG).show();
        }
    }

    private void readDeck(android.net.Uri uri) {
        try {
            String body;
            try (java.io.InputStream in = getContentResolver().openInputStream(uri)) {
                if (in == null) {
                    throw new java.io.IOException("no stream");
                }
                java.io.ByteArrayOutputStream buffer = new java.io.ByteArrayOutputStream();
                byte[] chunk = new byte[8192];
                int read;
                while ((read = in.read(chunk)) > 0) {
                    buffer.write(chunk, 0, read);
                }
                body = buffer.toString("UTF-8");
            }
            List<com.studamic.app.data.CardCsv.Row> rows = com.studamic.app.data.CardCsv.parse(body);
            if (rows.isEmpty()) {
                android.widget.Toast.makeText(this, R.string.cards_import_empty,
                        android.widget.Toast.LENGTH_LONG).show();
                return;
            }
            Db db = Db.get(this);
            java.util.Set<String> seen = new java.util.HashSet<>();
            for (Db.Card card : db.cards(subjectId)) {
                seen.add(key(card.front, card.back));
            }
            int added = 0;
            for (com.studamic.app.data.CardCsv.Row row : rows) {
                if (!seen.add(key(row.front, row.back))) {
                    continue;
                }
                db.addCard(subjectId, row.front, row.back);
                added++;
            }
            reload();
            android.widget.Toast.makeText(this,
                    getString(R.string.cards_import_done, Fmt.num(added)),
                    android.widget.Toast.LENGTH_LONG).show();
        } catch (Exception failure) {
            android.widget.Toast.makeText(this, R.string.cards_import_failed,
                    android.widget.Toast.LENGTH_LONG).show();
        }
    }

    private static String key(String front, String back) {
        return (front == null ? "" : front.trim()) + "\u0000" + (back == null ? "" : back.trim());
    }

    @Override
    protected void onResume() {
        super.onResume();
        reload();
    }

    /** Card text sits at the row's reading start, so an Arabic card in the English screen
     * does not jump to the far edge and read as a broken row. */
    private void start(TextView view) {
        view.setGravity(android.view.Gravity.START | android.view.Gravity.TOP);
        view.setTextAlignment(TextView.TEXT_ALIGNMENT_VIEW_START);
    }

    private void reload() {
        Db db = Db.get(this);
        int due = db.dueCards(subjectId);
        List<Db.Card> cards = db.cards(subjectId);
        int total = cards.size();
        dueLine.setText(getString(R.string.cards_due_line, Fmt.num(due),
                getResources().getQuantityString(R.plurals.cards_total, total, Fmt.num(total))));

        list.removeAllViews();
        if (cards.isEmpty()) {
            TextView empty = new TextView(this);
            empty.setText(R.string.cards_empty);
            empty.setTextColor(Tok.color(R.attr.tok_ink_label));
            empty.setTextSize(13f);
            int pad = Math.round(24 * getResources().getDisplayMetrics().density);
            empty.setPadding(pad, pad, pad, pad);
            list.addView(empty);
            return;
        }
        for (final Db.Card card : cards) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.VERTICAL);
            row.setBackgroundResource(R.drawable.bg_row);
            int padH = Math.round(24 * getResources().getDisplayMetrics().density);
            int padV = Math.round(14 * getResources().getDisplayMetrics().density);
            row.setPadding(padH, padV, padH, padV);

            TextView front = new TextView(this);
            front.setText(card.front);
            front.setTextColor(Tok.color(R.attr.tok_ink_primary));
            front.setTextSize(15f);
            start(front);
            row.addView(front);

            TextView back = new TextView(this);
            back.setText(card.back);
            back.setTextColor(Tok.color(R.attr.tok_ink_label));
            back.setTextSize(13f);
            start(back);
            row.addView(back);

            TextView state = new TextView(this);
            state.setText(getString(R.string.card_state, Fmt.num(card.reps),
                    Fmt.duration(card.intervalDays * 86_400_000L)));
            state.setTextColor(Tok.color(R.attr.tok_ink_label));
            state.setTextSize(11f);
            start(state);
            row.addView(state);

            row.setOnClickListener(v -> editCard(card));
            row.setOnLongClickListener(v -> {
                new AlertDialog.Builder(this)
                        .setMessage(R.string.card_delete_body)
                        .setPositiveButton(R.string.delete, (d, w) -> {
                            Db.get(this).deleteCard(card.id);
                            reload();
                        })
                        .setNegativeButton(R.string.cancel, null)
                        .show();
                return true;
            });
            list.addView(row, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        }
    }

    private void editCard(@Nullable final Db.Card card) {
        final Db db = Db.get(this);
        long targetSubject = card != null ? card.subjectId : subjectId;
        final long[] chosen = {targetSubject};

        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        int pad = Math.round(20 * getResources().getDisplayMetrics().density);
        box.setPadding(pad, pad / 2, pad, 0);

        final EditText front = new EditText(this);
        front.setHint(R.string.card_front_hint);
        if (card != null) {
            front.setText(card.front);
        }
        final EditText back = new EditText(this);
        back.setHint(R.string.card_back_hint);
        if (card != null) {
            back.setText(card.back);
        }
        box.addView(front);
        box.addView(back);

        if (card == null && chosen[0] <= 0L) {
            List<Db.Subject> subjects = db.subjects();
            if (subjects.isEmpty()) {
                new AlertDialog.Builder(this)
                        .setMessage(R.string.cards_need_subject)
                        .setPositiveButton(R.string.ok, null)
                        .show();
                return;
            }
            final String[] names = new String[subjects.size()];
            for (int i = 0; i < subjects.size(); i++) {
                names[i] = subjects.get(i).name;
            }
            chosen[0] = subjects.get(0).id;
            TextView picker = new TextView(this);
            picker.setText(getString(R.string.card_subject, names[0]));
            picker.setTextColor(Tok.color(R.attr.tok_signal_ink));
            picker.setTextSize(13f);
            picker.setPadding(0, pad / 2, 0, 0);
            final List<Db.Subject> subjectList = subjects;
            picker.setOnClickListener(v -> new AlertDialog.Builder(this)
                    .setItems(names, (d, which) -> {
                        chosen[0] = subjectList.get(which).id;
                        picker.setText(getString(R.string.card_subject, names[which]));
                    })
                    .show());
            box.addView(picker);
        }

        new AlertDialog.Builder(this)
                .setTitle(card == null ? R.string.cards_add : R.string.card_edit)
                .setView(box)
                .setPositiveButton(R.string.save, (d, w) -> {
                    String f = front.getText().toString().trim();
                    String b = back.getText().toString().trim();
                    if (TextUtils.isEmpty(f) || TextUtils.isEmpty(b)) {
                        return;
                    }
                    if (card == null) {
                        db.addCard(chosen[0], f, b);
                    } else {
                        db.updateCard(card.id, f, b);
                    }
                    reload();
                })
                .setNegativeButton(R.string.cancel, null)
                .show();
    }
}
