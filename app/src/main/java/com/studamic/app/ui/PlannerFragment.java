package com.studamic.app.ui;

import android.app.AlertDialog;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.ItemTouchHelper;
import androidx.recyclerview.widget.RecyclerView;

import com.studamic.app.R;
import com.studamic.app.ui.Tok;
import com.studamic.app.data.Db;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;

public class PlannerFragment extends Fragment {

    private TextView dayLabel;
    private TextView dayTotal;
    private TextView empty;
    private EditText newTask;
    private RecyclerView list;
    private ItemTouchHelper dragHelper;
    private com.studamic.app.ui.DayTimelineView timeline;
    private android.widget.TextView timelineEmpty;
    private Adapter adapter;
    private final List<Db.TaskItem> items = new ArrayList<>();
    private LocalDate day = LocalDate.now();

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        View root = inflater.inflate(R.layout.fragment_planner, container, false);
        dayLabel = root.findViewById(R.id.day_label);
        dayTotal = root.findViewById(R.id.day_total);
        empty = root.findViewById(R.id.planner_empty);
        newTask = root.findViewById(R.id.new_task);
        list = root.findViewById(R.id.task_list);
        Ui.padForNavBar(root.findViewById(R.id.planner_scroll));
        list.setLayoutManager(new LinearLayoutManager(getContext()));
        adapter = new Adapter();
        list.setAdapter(adapter);
        attachDragToReorder();

        root.findViewById(R.id.day_prev).setOnClickListener(v -> {
            day = day.minusDays(1);
            reload();
        });
        root.findViewById(R.id.day_next).setOnClickListener(v -> {
            day = day.plusDays(1);
            reload();
        });
        root.findViewById(R.id.day_today).setOnClickListener(v -> {
            day = LocalDate.now();
            reload();
        });
        newTask.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == android.view.inputmethod.EditorInfo.IME_ACTION_DONE
                    || actionId == android.view.inputmethod.EditorInfo.IME_ACTION_UNSPECIFIED) {
                addTask();
                return true;
            }
            return false;
        });
        root.findViewById(R.id.fab_add_task).setOnClickListener(v -> showAddDialog());
        root.findViewById(R.id.move_unfinished).setOnClickListener(v -> {
            if (getContext() == null) {
                return;
            }
            int moved = Db.get(getContext()).moveUndone(day.toString(), day.plusDays(1).toString());
            Toast.makeText(getContext(),
                    getString(moved == 0 ? R.string.planner_moved_none : R.string.planner_moved_count,
                            Fmt.num(moved)),
                    Toast.LENGTH_SHORT).show();
            reload();
        });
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

    /** The plus button: same job as the inline row, but always reachable. */
    private void showAddDialog() {
        if (getContext() == null) {
            return;
        }
        final android.widget.EditText input = new android.widget.EditText(getContext());
        input.setId(R.id.planner_task_input);
        input.setHint(R.string.planner_new_task);
        final android.widget.EditText estimate = new android.widget.EditText(getContext());
        estimate.setHint(R.string.task_estimate);
        estimate.setInputType(android.text.InputType.TYPE_CLASS_TEXT);
        final android.widget.TextView estimateWords = new android.widget.TextView(getContext());
        estimateWords.setTextSize(13f);
        estimateWords.setTextColor(Tok.color(R.attr.tok_signal_ink));
        estimate.addTextChangedListener(new android.text.TextWatcher() {
            public void beforeTextChanged(CharSequence c, int a, int b, int d) { }
            public void onTextChanged(CharSequence c, int a, int b, int d) { }
            public void afterTextChanged(android.text.Editable e) {
                int minutes = estimateMinutes(e.toString());
                estimateWords.setText(minutes <= 0
                        ? getString(R.string.dw_none) : Fmt.durationWords(minutes));
            }
        });
        android.widget.LinearLayout box = new android.widget.LinearLayout(getContext());
        box.setOrientation(android.widget.LinearLayout.VERTICAL);
        int pad = Math.round(20 * getResources().getDisplayMetrics().density);
        box.setPadding(pad, pad / 2, pad, 0);
        box.addView(input);
        box.addView(estimate);
        box.addView(estimateWords);
        final android.widget.Spinner repeat = new android.widget.Spinner(getContext());
        String[] repeatLabels = {
                getString(R.string.repeat_none),
                getString(R.string.repeat_daily),
                getString(R.string.repeat_weekly),
                getString(R.string.repeat_monthly)};
        repeat.setAdapter(new android.widget.ArrayAdapter<>(getContext(),
                android.R.layout.simple_spinner_dropdown_item, repeatLabels));
        box.addView(repeat);
        new androidx.appcompat.app.AlertDialog.Builder(getContext())
                .setTitle(R.string.planner_new_task)
                .setView(box)
                .setPositiveButton(R.string.add, (d, w) -> {
                    String title = input.getText().toString().trim();
                    if (!TextUtils.isEmpty(title)) {
                        Db.get(requireContext()).addTask(day.toString(), title,
                                parseEstimate(estimate.getText().toString()),
                                repeat.getSelectedItemPosition());
                        reload();
                    }
                })
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    private int parseEstimate(String raw) {
        return Math.max(0, Math.min(600, estimateMinutes(raw)));
    }

    /** "1:30" or "90" minutes. Small numbers without a colon are hours, as in the group goal. */
    private static int estimateMinutes(String raw) {
        if (raw == null) {
            return 0;
        }
        String value = Fmt.plainDigits(raw).trim();
        if (value.isEmpty()) {
            return 0;
        }
        try {
            if (value.contains(":")) {
                String[] parts = value.split(":");
                int h = Integer.parseInt(parts[0].trim());
                int m = parts.length > 1 && !parts[1].trim().isEmpty()
                        ? Integer.parseInt(parts[1].trim()) : 0;
                return h * 60 + Math.min(59, m);
            }
            int plain = Integer.parseInt(value);
            return plain <= 24 ? plain * 60 : plain;
        } catch (Exception e) {
            return 0;
        }
    }

    private void addTask() {
        if (getContext() == null) {
            return;
        }
        String title = newTask.getText().toString().trim();
        if (TextUtils.isEmpty(title)) {
            return;
        }
        Db.get(getContext()).addTask(day.toString(), title);
        newTask.setText("");
        hideKeyboard();
        reload();
    }

    private void hideKeyboard() {
        if (getContext() == null) {
            return;
        }
        android.view.inputmethod.InputMethodManager imm =
                (android.view.inputmethod.InputMethodManager) getContext()
                        .getSystemService(android.content.Context.INPUT_METHOD_SERVICE);
        if (imm != null && getView() != null) {
            imm.hideSoftInputFromWindow(getView().getWindowToken(), 0);
        }
    }

    private void reload() {
        if (getContext() == null) {
            return;
        }
        String dayText = Fmt.dayLong(day);
        if (day.equals(LocalDate.now())) {
            // the font draws a middle dot low enough to read as a full stop, so the separator is
            // scaled down to sit between the two words instead of ending a sentence
            String word = getString(R.string.planner_today);
            android.text.SpannableStringBuilder line =
                    new android.text.SpannableStringBuilder(dayText + " \u2022 " + word);
            int dot = dayText.length() + 1;
            line.setSpan(new android.text.style.RelativeSizeSpan(0.5f), dot, dot + 1,
                    android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            line.setSpan(new android.text.style.SuperscriptSpan(), dot, dot + 1,
                    android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            dayLabel.setText(line);
        } else {
            dayLabel.setText(dayText);
        }
        android.view.View todayChip = getView() == null ? null
                : getView().findViewById(R.id.day_today);
        if (todayChip != null) {
            todayChip.setVisibility(day.equals(LocalDate.now()) ? android.view.View.GONE
                    : android.view.View.VISIBLE);
        }
        ZoneId zone = ZoneId.systemDefault();
        long from = day.atStartOfDay(zone).toInstant().toEpochMilli();
        long to = day.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli();
        dayTotal.setText(getString(R.string.planner_day_total,
                Fmt.duration(Db.get(getContext()).totalBetween(from, to))));

        refreshTimeline(day);

        items.clear();
        items.addAll(Db.get(getContext()).tasks(day.toString()));
        adapter.notifyDataSetChanged();
        empty.setVisibility(items.isEmpty() ? View.VISIBLE : View.GONE);
        list.setVisibility(items.isEmpty() ? View.GONE : View.VISIBLE);
    }

    /** Long-press a task and drag it up or down; the order is saved for the day. */
    /** The day as blocks by the hour, including a session that is running right now. */
    private void refreshTimeline(java.time.LocalDate day) {
        if (getContext() == null) {
            return;
        }
        if (timeline == null) {
            View root = getView();
            if (root == null) {
                return;
            }
            timeline = root.findViewById(R.id.day_timeline);
            timelineEmpty = root.findViewById(R.id.day_timeline_empty);
        }
        java.time.ZoneId zone = java.time.ZoneId.systemDefault();
        long from = day.atStartOfDay(zone).toInstant().toEpochMilli();
        long to = day.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli();
        java.util.List<Db.Session> sessions =
                new java.util.ArrayList<>(Db.get(getContext()).sessionsBetween(from, to));
        com.studamic.app.timer.TimerEngine engine =
                com.studamic.app.timer.TimerEngine.get(getContext());
        long now = System.currentTimeMillis();
        if (engine.isRunning() && engine.hasSession()) {
            Db.Session live = new Db.Session();
            live.id = -1L;
            live.subjectId = engine.subjectId();
            live.subjectColor = engine.subjectId() == 0L
                    ? Tok.color(getContext(), R.attr.tok_signal_ink) : 0xFF1E6BFF;
            live.startMs = now - engine.elapsedMs();
            live.endMs = now;
            sessions.add(live);
        }
        if (timeline != null) {
            timeline.setSessions(sessions, now);
        }
        if (timelineEmpty != null) {
            timelineEmpty.setVisibility(sessions.isEmpty() ? View.VISIBLE : View.GONE);
        }
    }

    private void attachDragToReorder() {
        if (dragHelper != null || getContext() == null) {
            return;
        }
        ItemTouchHelper.SimpleCallback callback = new ItemTouchHelper.SimpleCallback(
                ItemTouchHelper.UP | ItemTouchHelper.DOWN, 0) {
            @Override
            public boolean onMove(@NonNull RecyclerView recyclerView,
                                  @NonNull RecyclerView.ViewHolder viewHolder,
                                  @NonNull RecyclerView.ViewHolder target) {
                int from = viewHolder.getBindingAdapterPosition();
                int to = target.getBindingAdapterPosition();
                if (from < 0 || to < 0 || from >= items.size() || to >= items.size()) {
                    return false;
                }
                Db.TaskItem moved = items.remove(from);
                items.add(to, moved);
                adapter.notifyItemMoved(from, to);
                java.util.List<Long> ids = new java.util.ArrayList<>();
                for (Db.TaskItem item : items) {
                    ids.add(item.id);
                }
                Db.get(requireContext()).setTaskOrder(ids);
                return true;
            }

            @Override
            public void onSwiped(@NonNull RecyclerView.ViewHolder viewHolder, int direction) {
                // dragging only; swiping is not a gesture here
            }

            @Override
            public boolean isLongPressDragEnabled() {
                return true;
            }
        };
        dragHelper = new ItemTouchHelper(callback);
        dragHelper.attachToRecyclerView(list);
    }

    private void editTask(final Db.TaskItem task) {
        if (getContext() == null) {
            return;
        }
        final EditText input = new EditText(getContext());
        input.setText(task.title);
        new AlertDialog.Builder(getContext())
                .setTitle(R.string.planner_edit_title)
                .setView(input)
                .setPositiveButton(R.string.save, (d, w) -> {
                    String title = input.getText().toString().trim();
                    if (!TextUtils.isEmpty(title)) {
                        Db.get(getContext()).updateTaskTitle(task.id, title);
                        reload();
                    }
                })
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    private class Adapter extends RecyclerView.Adapter<Adapter.Holder> {

        class Holder extends RecyclerView.ViewHolder {
            final CheckBox check;
            final TextView title;
            final TextView delete;
            final TextView spent;

            Holder(View itemView) {
                super(itemView);
                check = itemView.findViewById(R.id.task_check);
                title = itemView.findViewById(R.id.task_title);
                delete = itemView.findViewById(R.id.task_delete);
                spent = itemView.findViewById(R.id.task_spent);
            }
        }

        @NonNull
        @Override
        public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View v = LayoutInflater.from(parent.getContext())
                    .inflate(R.layout.item_task, parent, false);
            return new Holder(v);
        }

        @Override
        public void onBindViewHolder(@NonNull final Holder holder, int position) {
            final Db.TaskItem task = items.get(position);
            holder.title.setText(task.title);
            holder.delete.setContentDescription(getString(R.string.delete));
            holder.title.setPaintFlags(task.done
                    ? holder.title.getPaintFlags() | android.graphics.Paint.STRIKE_THRU_TEXT_FLAG
                    : holder.title.getPaintFlags() & ~android.graphics.Paint.STRIKE_THRU_TEXT_FLAG);
            holder.check.setOnCheckedChangeListener(null);
            holder.check.setChecked(task.done);
            holder.check.setOnCheckedChangeListener((buttonView, isChecked) -> {
                if (getContext() != null) {
                    Db.get(getContext()).setTaskDone(task.id, isChecked);
                    reload();
                }
            });
            holder.spent.setText(task.spentMs > 0L ? Fmt.duration(task.spentMs) : "");
            // Tapping the row starts a session for the task; long-press edits it.
            holder.itemView.setOnClickListener(v -> {
                if (getActivity() instanceof com.studamic.app.MainActivity) {
                    ((com.studamic.app.MainActivity) getActivity()).openTimerForTask(task.id);
                }
            });
            holder.title.setOnClickListener(v -> {
                if (getActivity() instanceof com.studamic.app.MainActivity) {
                    ((com.studamic.app.MainActivity) getActivity()).openTimerForTask(task.id);
                }
            });
            holder.title.setOnLongClickListener(v -> {
                editTask(task);
                return true;
            });
            holder.delete.setOnClickListener(v -> {
                if (getContext() != null) {
                    Db.get(getContext()).deleteTask(task.id);
                    reload();
                }
            });
        }

        @Override
        public int getItemCount() {
            return items.size();
        }
    }
}
