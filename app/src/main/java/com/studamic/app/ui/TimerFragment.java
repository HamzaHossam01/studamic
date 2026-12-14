package com.studamic.app.ui;

import android.widget.CompoundButton;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.button.MaterialButtonToggleGroup;
import com.studamic.app.R;
import com.studamic.app.ui.Tok;
import com.studamic.app.data.Db;
import com.studamic.app.data.Prefs;
import com.studamic.app.sound.FocusSoundEngine;
import com.studamic.app.timer.TimerEngine;

import java.util.ArrayList;
import java.util.List;

public class TimerFragment extends Fragment {

    private Spinner spinner;
    private TextView timeView;
    private TextView phaseView;
    private TextView cycleView;
    private TextView subjectHint;
    private Button startButton;
    private Button finishButton;
    private RingProgressView ring;
    private TextView soundChip;
    private MaterialButtonToggleGroup modeGroup;
    private CompoundButton strictRowSwitch;
    private android.widget.TextView batteryState;
    private CompoundButton floatingSwitch;
    private android.widget.TextView floatingHint;
    /** Set while the overlay permission screen is open, so we know to re-read it on return. */
    private boolean askedForOverlay;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private Runnable poller;

    private final List<Db.Subject> subjects = new ArrayList<>();

    /**
     * On a short phone the timer used to run past the fold, so Start was half hidden and the note
     * under it never showed. The ring gives up height first; nothing else changes.
     */
    private void fitShortScreen(View root) {
        float density = getResources().getDisplayMetrics().density;
        float dpHeight = getResources().getDisplayMetrics().heightPixels / density;
        if (dpHeight >= 700f) {
            return;
        }
        View box = root.findViewById(R.id.timer_ring_box);
        View ring = root.findViewById(R.id.timer_ring);
        if (box == null || ring == null) {
            return;
        }
        float sideDp = Math.max(150f, Math.min(196f, dpHeight * 0.30f));
        int side = Math.round(sideDp * density);
        ViewGroup.LayoutParams boxParams = box.getLayoutParams();
        boxParams.height = side;
        box.setLayoutParams(boxParams);
        ViewGroup.LayoutParams ringParams = ring.getLayoutParams();
        ringParams.width = side;
        ringParams.height = side;
        ring.setLayoutParams(ringParams);
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        View root = inflater.inflate(R.layout.fragment_timer, container, false);
        Ui.styleSegments(root.findViewById(R.id.mode_group));
        fitShortScreen(root);
        Ui.padForNavBar(root);
        spinner = root.findViewById(R.id.subject_spinner);
        timeView = root.findViewById(R.id.time_text);
        phaseView = root.findViewById(R.id.phase_label);
        cycleView = root.findViewById(R.id.cycle_text);
        subjectHint = root.findViewById(R.id.subject_hint);
        startButton = root.findViewById(R.id.btn_start);
        finishButton = root.findViewById(R.id.btn_finish);
        ring = root.findViewById(R.id.timer_ring);
        soundChip = root.findViewById(R.id.sound_chip);
        soundChip.setOnClickListener(v -> showSoundDialog());
        modeGroup = root.findViewById(R.id.mode_group);
        root.findViewById(R.id.timer_battery_row).setOnClickListener(v -> {
            if (!com.studamic.app.util.Perms.openBatterySettings(requireActivity())) {
                new android.app.AlertDialog.Builder(requireContext())
                        .setTitle(R.string.battery_row_title)
                        .setMessage(R.string.battery_blocked)
                        .setPositiveButton(R.string.ok, null)
                        .show();
            }
        });
        batteryState = root.findViewById(R.id.timer_battery_state);
        floatingSwitch = root.findViewById(R.id.timer_floating_switch);
        floatingHint = root.findViewById(R.id.timer_floating_hint);
        floatingSwitch.setOnCheckedChangeListener((buttonView, checked) ->
                onFloatingToggled(checked));
        strictRowSwitch = root.findViewById(R.id.timer_strict_switch);
        strictRowSwitch.setOnCheckedChangeListener((buttonView, checked) ->
                // the choice becomes the default for the next session, as Settings does
                new Prefs(requireContext()).setStrictFocus(checked));
        // the whole row is the target: the switch itself is small on a phone, and these are
        // preferences, so they must be settable at any time, before a session and during one
        root.findViewById(R.id.timer_strict_row).setOnClickListener(v -> strictRowSwitch.toggle());
        root.findViewById(R.id.timer_floating_row).setOnClickListener(v -> floatingSwitch.toggle());

        // Two controls, as the reference draws them: one primary that starts, pauses and resumes,
        // one secondary that finishes and stores the session.
        startButton.setOnClickListener(v -> {
            if (TimerEngine.get(requireContext()).isRunning()) {
                onPauseClicked();
            } else {
                onStartClicked();
            }
        });
        finishButton.setOnClickListener(v -> onStopClicked());
        root.findViewById(R.id.timer_gear).setOnClickListener(v ->
                startActivity(new android.content.Intent(getContext(),
                        com.studamic.app.SettingsActivity.class)));

        modeGroup.check(TimerEngine.get(requireContext()).isPomodoro()
                ? R.id.mode_pomodoro : R.id.mode_free);
        paintSegment();
        modeGroup.addOnButtonCheckedListener((group, checkedId, isChecked) -> {
            if (isChecked) {
                paintSegment();
            }
            if (isChecked && TimerEngine.get(requireContext()).isRunning()) {
                Toast.makeText(getContext(), R.string.timer_mode_change_running, Toast.LENGTH_SHORT).show();
            }
        });

        spinner.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                updateButtons();
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {
            }
        });
        return root;
    }

    @Override
    public void onResume() {
        super.onResume();
        loadSubjects();
        updateSoundChip();
        updateStrictRow();
        updateBatteryRow();
        // back from the permission screen: a refusal settles the setting, an allow turns it on
        if (askedForOverlay) {
            askedForOverlay = false;
            if (!com.studamic.app.overlay.FloatingTimer.canDraw(requireContext())) {
                new Prefs(requireContext()).setFloatingTimer(false);
            }
        }
        updateFloatingRow();
        startPolling();
    }

    // ------------------------------------------------------------------ sound

    private String soundName(String type) {
        if (FocusSoundEngine.RAIN.equals(type)) {
            return getString(R.string.sound_rain);
        }
        if (FocusSoundEngine.CAFE.equals(type)) {
            return getString(R.string.sound_cafe);
        }
        if (FocusSoundEngine.BROWN.equals(type)) {
            return getString(R.string.sound_brown);
        }
        if (FocusSoundEngine.FAN.equals(type)) {
            return getString(R.string.sound_fan);
        }
        return getString(R.string.sound_off);
    }

    private void updateSoundChip() {
        if (getContext() == null || soundChip == null) {
            return;
        }
        Prefs prefs = new Prefs(requireContext());
        String type = prefs.soundEnabled() ? prefs.soundType() : FocusSoundEngine.OFF;
        soundChip.setText(getString(R.string.sound_chip, soundName(type)));
    }

    /** The focus sound picker: five beds, one volume, saved for the next session. */
    private void showSoundDialog() {
        if (getContext() == null) {
            return;
        }
        final Prefs prefs = new Prefs(requireContext());
        final String[] values = {FocusSoundEngine.OFF, FocusSoundEngine.RAIN,
                FocusSoundEngine.CAFE, FocusSoundEngine.BROWN, FocusSoundEngine.FAN};
        final String[] labels = {getString(R.string.sound_off), getString(R.string.sound_rain),
                getString(R.string.sound_cafe), getString(R.string.sound_brown),
                getString(R.string.sound_fan)};

        int pad = Math.round(20 * getResources().getDisplayMetrics().density);
        android.widget.LinearLayout box = new android.widget.LinearLayout(getContext());
        box.setOrientation(android.widget.LinearLayout.VERTICAL);
        box.setPadding(pad, pad / 2, pad, 0);

        final android.widget.RadioGroup group = new android.widget.RadioGroup(getContext());
        String current = prefs.soundEnabled() ? prefs.soundType() : FocusSoundEngine.OFF;
        for (int i = 0; i < values.length; i++) {
            android.widget.RadioButton radio = new android.widget.RadioButton(getContext());
            radio.setId(1000 + i);
            radio.setText(labels[i]);
            radio.setTextColor(Tok.color(R.attr.tok_ink_primary));
            radio.setChecked(values[i].equals(current));
            group.addView(radio);
        }
        box.addView(group);

        android.widget.TextView volumeLabel = new android.widget.TextView(getContext());
        volumeLabel.setText(R.string.sound_volume);
        volumeLabel.setTextColor(Tok.color(R.attr.tok_ink_label));
        box.addView(volumeLabel);

        final android.widget.SeekBar volume = new android.widget.SeekBar(getContext());
        volume.setMax(100);
        volume.setProgress(prefs.soundVolume());
        box.addView(volume);

        volume.setOnSeekBarChangeListener(new android.widget.SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(android.widget.SeekBar bar, int value, boolean fromUser) {
                FocusSoundEngine.get(requireContext()).setVolume(value / 100f);
            }

            @Override
            public void onStartTrackingTouch(android.widget.SeekBar bar) {
            }

            @Override
            public void onStopTrackingTouch(android.widget.SeekBar bar) {
            }
        });

        new androidx.appcompat.app.AlertDialog.Builder(getContext())
                .setTitle(R.string.sound_title)
                .setView(box)
                .setPositiveButton(R.string.save, (d, w) -> {
                    int checked = group.getCheckedRadioButtonId();
                    int index = checked >= 1000 ? checked - 1000 : 0;
                    String picked = values[Math.max(0, Math.min(values.length - 1, index))];
                    prefs.setSoundType(picked);
                    prefs.setSoundEnabled(!FocusSoundEngine.OFF.equals(picked));
                    prefs.setSoundVolume(volume.getProgress());
                    boolean running = TimerEngine.get(requireContext()).isRunning();
                    if (running) {
                        if (FocusSoundEngine.OFF.equals(picked)) {
                            FocusSoundEngine.get(requireContext()).stop();
                        } else {
                            FocusSoundEngine.get(requireContext()).start(picked,
                                    volume.getProgress() / 100f);
                        }
                    }
                    updateSoundChip();
                })
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    /** Planner row: attach the task and start straight away. */
    public void startForTask(long taskId) {
        if (getContext() == null) {
            return;
        }
        TimerEngine engine = TimerEngine.get(requireContext());
        engine.setTask(taskId);
        if (!engine.isRunning()) {
            startNow();
        }
        updateButtons();
        updateTexts();
        updateStrictRow();
        updateBatteryRow();
    }

    @Override
    public void onPause() {
        super.onPause();
        stopPolling();
    }

    private void loadSubjects() {
        if (getContext() == null) {
            return;
        }
        subjects.clear();
        subjects.addAll(Db.get(getContext()).subjects());
        List<String> names = new ArrayList<>();
        names.add(getString(R.string.free_session));
        for (Db.Subject s : subjects) {
            names.add(s.name);
        }
        ArrayAdapter<String> adapter = new ArrayAdapter<>(getContext(),
                android.R.layout.simple_spinner_item, names);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spinner.setAdapter(adapter);

        TimerEngine engine = TimerEngine.get(requireContext());
        subjectHint.setVisibility(View.GONE);

        if (engine.subjectId() == 0L) {
            spinner.setSelection(0);
        } else if (engine.subjectId() > 0L) {
            for (int i = 0; i < subjects.size(); i++) {
                if (subjects.get(i).id == engine.subjectId()) {
                    spinner.setSelection(i + 1);
                    break;
                }
            }
        } else {
            long last = new Prefs(requireContext()).lastSubjectId();
            int selection = 0;
            for (int i = 0; i < subjects.size(); i++) {
                if (subjects.get(i).id == last) {
                    selection = i + 1;
                    break;
                }
            }
            spinner.setSelection(selection);
        }
        updateButtons();
        updateTexts();
        updateStrictRow();
        updateBatteryRow();
    }

    private void startPolling() {
        stopPolling();
        poller = new Runnable() {
            @Override
            public void run() {
                updateTexts();
                updateButtons();
                handler.postDelayed(this, 250L);
            }
        };
        handler.post(poller);
    }

    private void stopPolling() {
        if (poller != null) {
            handler.removeCallbacks(poller);
            poller = null;
        }
    }

    /** The chosen cell is ink and semibold; the other keeps the hairline and steps back. */
    private void paintSegment() {
        if (modeGroup == null) {
            return;
        }
        for (int i = 0; i < modeGroup.getChildCount(); i++) {
            android.view.View child = modeGroup.getChildAt(i);
            if (child instanceof android.widget.TextView) {
                android.widget.TextView label = (android.widget.TextView) child;
                boolean on = label.getId() == modeGroup.getCheckedButtonId();
                label.setTypeface(on ? Faces.semibold(getContext()) : Faces.regular(getContext()));
            }
        }
    }

    private void updateTexts() {
        if (getContext() == null) {
            return;
        }
        TimerEngine engine = TimerEngine.get(requireContext());
        if (engine.isPomodoro()) {
            timeView.setText(Fmt.clock(engine.phaseRemainingMs()));
            long phaseElapsed = engine.phaseElapsedMs();
            long phaseTotal = phaseElapsed + engine.phaseRemainingMs();
            ring.setProgress(phaseTotal > 0L ? phaseElapsed / (float) phaseTotal : 0f);
            boolean work = TimerEngine.PHASE_WORK.equals(engine.phase());
            phaseView.setText(work ? R.string.timer_phase_focus : R.string.timer_phase_break);
            cycleView.setVisibility(View.VISIBLE);
            cycleView.setText(getString(R.string.timer_cycles, Fmt.num(engine.cycles())));
        } else {
            timeView.setText(Fmt.clock(engine.elapsedMs()));
            phaseView.setText(engine.isRunning() ? R.string.timer_phase_running : R.string.timer_phase_stopped);
            // free mode has no cycles; repeating the mode name here says nothing
            cycleView.setVisibility(View.GONE);
            // the ring belongs to the session: stopped, it is only the track
            ring.setProgress(engine.isRunning() || engine.elapsedMs() > 0L
                    ? Math.min(1f, engine.elapsedMs() / (2f * 3600000f))
                    : 0f);
        }
    }

    /**
     * The switch tells the truth: on only when the setting is on and the permission is really
     * granted. Turning it on asks for the permission; refusing leaves it off and says why.
     */
    private void onFloatingToggled(boolean wanted) {
        if (getContext() == null) {
            return;
        }
        Prefs prefs = new Prefs(requireContext());
        if (!wanted) {
            prefs.setFloatingTimer(false);
            com.studamic.app.overlay.FloatingTimer.stop();
            updateFloatingRow();
            return;
        }
        prefs.setFloatingTimer(true);
        if (com.studamic.app.overlay.FloatingTimer.canDraw(requireContext())) {
            com.studamic.app.overlay.FloatingTimer.start(requireContext());
            updateFloatingRow();
            return;
        }
        askedForOverlay = true;
        try {
            android.content.Intent intent = new android.content.Intent(
                    android.provider.Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    android.net.Uri.parse("package:" + requireContext().getPackageName()));
            startActivity(intent);
        } catch (android.content.ActivityNotFoundException | SecurityException e) {
            askedForOverlay = false;
            prefs.setFloatingTimer(false);
        }
        // the switch tells the truth right away: still off until the permission really exists
        updateFloatingRow();
    }

    /** Reads the permission again on every resume, so a revoked permission shows immediately. */
    private void updateFloatingRow() {
        if (floatingSwitch == null || getContext() == null) {
            return;
        }
        Prefs prefs = new Prefs(requireContext());
        boolean allowed = com.studamic.app.overlay.FloatingTimer.canDraw(requireContext());
        boolean on = prefs.floatingTimer() && allowed;
        floatingSwitch.setOnCheckedChangeListener(null);
        floatingSwitch.setChecked(on);
        floatingSwitch.setOnCheckedChangeListener((buttonView, checked) ->
                onFloatingToggled(checked));
        boolean blocked = prefs.floatingTimer() && !allowed;
        floatingHint.setText(blocked ? R.string.floating_permission : R.string.floating_hint);
        if (on) {
            com.studamic.app.overlay.FloatingTimer.start(requireContext());
        }
    }

    /** Always read the real state on resume, so the row can never lie. */
    private void updateBatteryRow() {
        if (batteryState == null || getContext() == null) {
            return;
        }
        boolean exempt = com.studamic.app.util.Perms.batteryUnrestricted(requireContext());
        batteryState.setText(exempt ? R.string.battery_state_exempt : R.string.battery_state_restricted);
        batteryState.setTextColor(Tok.color(exempt ? R.attr.tok_signal_ink : R.attr.tok_ink_label));
    }

    /** Shows the session's strict setting: the default before a session, the live one during it. */
    private void updateStrictRow() {
        if (strictRowSwitch == null || getContext() == null) {
            return;
        }
        com.studamic.app.timer.TimerEngine engine =
                com.studamic.app.timer.TimerEngine.get(requireContext());
        boolean running = engine.isRunning() && engine.hasSession();
        boolean on = running ? engine.sessionStrict()
                : new Prefs(requireContext()).strictFocus();
        strictRowSwitch.setOnCheckedChangeListener(null);
        strictRowSwitch.setChecked(on);
        // always settable: it is a preference, not session state
        strictRowSwitch.setEnabled(true);
        strictRowSwitch.setOnCheckedChangeListener((buttonView, checked) ->
                new Prefs(requireContext()).setStrictFocus(checked));
    }

    private void updateButtons() {
        if (getContext() == null) {
            return;
        }
        TimerEngine engine = TimerEngine.get(requireContext());
        boolean running = engine.isRunning();
        boolean hasSession = engine.subjectId() >= 0 && engine.elapsedMs() > 0;
        startButton.setEnabled(true);
        startButton.setText(running ? R.string.timer_btn_pause
                : (hasSession ? R.string.timer_btn_resume : R.string.timer_btn_start));
        finishButton.setEnabled(hasSession);
    }

    private void onStartClicked() {
        TimerEngine engine = TimerEngine.get(requireContext());
        if (engine.isRunning()) {
            return;
        }
        int pos = spinner.getSelectedItemPosition();
        if (pos < 0 || pos > subjects.size()) {
            pos = 0;
        }
        if (engine.subjectId() >= 0) {
            engine.resume(requireContext());
            return;
        }
        String mode = modeGroup.getCheckedButtonId() == R.id.mode_pomodoro
                ? TimerEngine.MODE_POMODORO : TimerEngine.MODE_FREE;
        if (pos == 0) {
            // Free session: no subject, no intention, nothing to pick first.
            engine.start(requireContext(), 0L, "", mode);
            updateButtons();
            updateTexts();
            updateStrictRow();
            return;
        }
        Db.Subject subject = subjects.get(pos - 1);
        askIntention(subject, mode);
    }

    /** The optional intention screen: a du'a and one line of intent before the timer runs. */
    private void askIntention(final Db.Subject subject, final String mode) {
        android.widget.LinearLayout box = new android.widget.LinearLayout(getContext());
        box.setOrientation(android.widget.LinearLayout.VERTICAL);
        int pad = Math.round(20 * getResources().getDisplayMetrics().density);
        box.setPadding(pad, pad, pad, pad);
        android.widget.TextView dua = new android.widget.TextView(getContext());
        dua.setText(R.string.intent_dua);
        dua.setTextSize(16f);
        box.addView(dua);
        final android.widget.EditText input = new android.widget.EditText(getContext());
        input.setHint(R.string.intent_hint);
        box.addView(input);

        // Strict is chosen per session; the choice becomes the default for the next one.
        android.widget.TextView strictLabel = new android.widget.TextView(getContext());
        strictLabel.setText(R.string.session_strict_label);
        strictLabel.setTextSize(13f);
        strictLabel.setTextColor(Tok.color(R.attr.tok_ink_label));
        box.addView(strictLabel);
        final android.widget.Switch strictSwitch = new android.widget.Switch(getContext());
        strictSwitch.setText(R.string.settings_strict);
        strictSwitch.setTextColor(Tok.color(R.attr.tok_ink_primary));
        strictSwitch.setChecked(new Prefs(requireContext()).strictFocus());
        box.addView(strictSwitch);

        new androidx.appcompat.app.AlertDialog.Builder(getContext())
                .setTitle(R.string.intent_title)
                .setView(box)
                .setPositiveButton(R.string.intent_start, (d, w) ->
                        begin(subject, mode, input.getText().toString().trim(),
                                strictSwitch.isChecked()))
                .setNegativeButton(R.string.intent_skip, (d, w) ->
                        begin(subject, mode, "", strictSwitch.isChecked()))
                .show();
    }

    private void begin(Db.Subject subject, String mode, String intention, boolean strict) {
        new Prefs(requireContext()).setStrictFocus(strict);
        TimerEngine.get(requireContext()).start(requireContext(), subject.id, subject.name, mode,
                intention, strict);
        updateButtons();
        updateTexts();
    }

    /** After a stored session: a one-line note, saved onto the session row. */
    private void askNote(final long sessionId) {
        if (getContext() == null || sessionId <= 0L) {
            return;
        }
        final android.widget.EditText input = new android.widget.EditText(getContext());
        input.setHint(R.string.note_hint);
        new androidx.appcompat.app.AlertDialog.Builder(getContext())
                .setTitle(R.string.note_title)
                .setView(input)
                .setPositiveButton(R.string.note_save, (d, w) ->
                        Db.get(requireContext()).updateSessionNote(sessionId, input.getText().toString()))
                .setNegativeButton(R.string.note_skip, null)
                .show();
    }

    private void onPauseClicked() {
        TimerEngine engine = TimerEngine.get(requireContext());
        if (engine.isRunning()) {
            engine.pause(requireContext());
        } else if (engine.subjectId() >= 0) {
            engine.resume(requireContext());
        }
        updateButtons();
        updateTexts();
    }

    private void onStopClicked() {
        TimerEngine engine = TimerEngine.get(requireContext());
        boolean stored = engine.stop(requireContext());
        if (stored) {
            showSummary(engine.lastStoredSessionId(), engine.lastStudiedMs,
                    engine.lastDistractionCount, engine.lastDistractedMs, engine.lastTaskId);
        } else {
            Toast.makeText(getContext(), R.string.timer_nothing_saved, Toast.LENGTH_SHORT).show();
        }
        updateSoundChip();
        updateButtons();
        updateTexts();
    }

    /** What the session was worth: time kept, distractions noticed, the note, and the task offer. */
    private void showSummary(final long sessionId, long studiedMs, int distractions,
                             long distractedMs, final long taskId) {
        if (getContext() == null) {
            return;
        }
        StringBuilder body = new StringBuilder(Fmt.duration(studiedMs));
        if (distractions > 0) {
            body.append(" · ").append(getString(R.string.session_summary_distracted,
                    Fmt.num(distractions), Fmt.duration(distractedMs)));
        } else {
            body.append(" · ").append(getString(R.string.session_summary_clean));
        }

        final android.widget.EditText input = new android.widget.EditText(getContext());
        input.setHint(R.string.note_hint);
        android.widget.LinearLayout box = new android.widget.LinearLayout(getContext());
        box.setOrientation(android.widget.LinearLayout.VERTICAL);
        int pad = Math.round(20 * getResources().getDisplayMetrics().density);
        box.setPadding(pad, pad / 2, pad, 0);
        android.widget.TextView line = new android.widget.TextView(getContext());
        line.setText(body.toString());
        line.setTextColor(Tok.color(R.attr.tok_ink_label));
        box.addView(line);
        box.addView(input);

        boolean offerTask = false;
        if (taskId > 0L) {
            int estimate = Db.get(requireContext()).taskEstimate(taskId);
            long spent = Db.get(requireContext()).taskSpent(taskId);
            if (estimate > 0 && spent >= estimate * 60_000L) {
                offerTask = true;
                android.widget.TextView offer = new android.widget.TextView(getContext());
                offer.setText(getString(R.string.task_done_offer,
                        Db.get(requireContext()).taskTitle(taskId)));
                offer.setTextColor(Tok.color(R.attr.tok_signal_ink));
                box.addView(offer);
            }
        }

        androidx.appcompat.app.AlertDialog.Builder builder =
                new androidx.appcompat.app.AlertDialog.Builder(getContext())
                        .setTitle(R.string.session_summary_title)
                        .setView(box)
                        .setPositiveButton(R.string.note_save, (d, w) ->
                                Db.get(requireContext()).updateSessionNote(sessionId,
                                        input.getText().toString()))
                        .setNegativeButton(R.string.note_skip, null);
        if (offerTask) {
            builder.setNeutralButton(R.string.task_done_yes, (d, w) -> {
                Db.get(requireContext()).setTaskDone(taskId, true);
                Db.get(requireContext()).updateSessionNote(sessionId, input.getText().toString());
            });
        }
        builder.show();
    }

    /** Notification action: change the subject of the running session without losing its time. */
    public void pickSubjectNow() {
        if (getContext() == null) {
            return;
        }
        final java.util.List<String> names = new java.util.ArrayList<>();
        names.add(getString(R.string.free_session));
        for (Db.Subject subject : subjects) {
            names.add(subject.name);
        }
        new android.app.AlertDialog.Builder(requireContext())
                .setTitle(R.string.notif_action_switch)
                .setItems(names.toArray(new String[0]), (dialog, which) -> {
                    long id = which == 0 ? 0L : subjects.get(which - 1).id;
                    String name = which == 0 ? "" : subjects.get(which - 1).name;
                    TimerEngine.get(requireContext()).switchSubject(requireContext(), id, name);
                    loadSubjects();
                    updateTexts();
                })
                .show();
    }

    /** Called from the launcher shortcut: a free session, whatever the picker shows. */
    public void startFreeNow() {
        if (getContext() == null) {
            return;
        }
        TimerEngine engine = TimerEngine.get(requireContext());
        if (engine.isRunning()) {
            return;
        }
        // the view may not be built yet when a launcher shortcut starts the app
        String mode = modeGroup != null
                && modeGroup.getCheckedButtonId() == R.id.mode_pomodoro
                ? TimerEngine.MODE_POMODORO : TimerEngine.MODE_FREE;
        engine.start(requireContext(), 0L, "", mode);
        updateButtons();
        updateTexts();
        updateStrictRow();
    }

    /** Called from the home screen's one-tap start. */
    public void startNow() {
        if (getContext() == null) {
            return;
        }
        TimerEngine engine = TimerEngine.get(requireContext());
        if (engine.isRunning()) {
            return;
        }
        if (engine.subjectId() >= 0) {
            engine.resume(requireContext());
        } else {
            onStartClicked();
        }
        updateButtons();
        updateTexts();
    }
}
