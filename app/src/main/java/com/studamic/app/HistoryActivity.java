package com.studamic.app;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.studamic.app.data.Db;
import com.studamic.app.ui.Fmt;

import java.util.ArrayList;
import java.util.List;

public class HistoryActivity extends com.studamic.app.ui.StudamicActivity {

    @Override
    protected void attachBaseContext(android.content.Context base) {
        super.attachBaseContext(com.studamic.app.util.AppLocale.wrap(base));
    }

    private final List<Db.Session> items = new ArrayList<>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_history);
        com.studamic.app.ui.Ui.padForSystemBar(findViewById(R.id.history_list));
        findViewById(R.id.screen_back).setOnClickListener(v -> finish());
        if (getSupportActionBar() != null) {
            getSupportActionBar().setTitle(R.string.history_title);
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
        }
        items.addAll(Db.get(this).recentSessions(300));

        RecyclerView list = findViewById(R.id.history_list);
        list.setLayoutManager(new LinearLayoutManager(this));
        list.setAdapter(new Adapter());
        findViewById(R.id.history_empty).setVisibility(items.isEmpty() ? View.VISIBLE : View.GONE);
    }

    @Override
    public boolean onSupportNavigateUp() {
        finish();
        return true;
    }

    private class Adapter extends RecyclerView.Adapter<Adapter.Holder> {

        class Holder extends RecyclerView.ViewHolder {
            final TextView subject;
            final TextView duration;
            final TextView meta;

            Holder(View v) {
                super(v);
                subject = v.findViewById(R.id.session_subject);
                duration = v.findViewById(R.id.session_duration);
                meta = v.findViewById(R.id.session_meta);
            }
        }

        @NonNull
        @Override
        public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            return new Holder(LayoutInflater.from(parent.getContext())
                    .inflate(R.layout.item_session, parent, false));
        }

        @Override
        public void onBindViewHolder(@NonNull Holder holder, int position) {
            Db.Session s = items.get(position);
            holder.subject.setText(s.subjectName);
            holder.duration.setText(Fmt.duration(s.durationMs));
            String mode = getString("pomodoro".equals(s.mode)
                    ? R.string.timer_mode_pomodoro : R.string.timer_mode_free);
            String day = Fmt.dateShort(java.time.Instant.ofEpochMilli(s.startMs)
                    .atZone(java.time.ZoneId.systemDefault()).toLocalDate());
            // the two times are one numeric run: without the marks an Arabic line shows them reversed
            String range = "\u200E" + Fmt.time(s.startMs) + " - " + Fmt.time(s.endMs) + "\u200E";
            String meta = day + " · " + range + " · " + mode;
            if (!s.note.isEmpty()) {
                meta = meta + "\n" + getString(R.string.session_note_prefix, s.note);
            }
            holder.meta.setText(meta);
        }

        @Override
        public int getItemCount() {
            return items.size();
        }
    }
}
