package com.studamic.app.ui;

import android.content.Intent;
import android.graphics.Typeface;
import android.os.Bundle;
import android.text.InputType;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.text.Editable;
import android.text.TextWatcher;
import android.widget.LinearLayout;
import android.widget.NumberPicker;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;

import com.google.android.gms.auth.api.signin.GoogleSignIn;
import com.google.android.gms.auth.api.signin.GoogleSignInAccount;
import com.google.firebase.firestore.DocumentSnapshot;
import com.studamic.app.BuildConfig;
import com.studamic.app.R;
import com.studamic.app.cloud.Cloud;
import com.studamic.app.data.Db;
import com.studamic.app.data.Prefs;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;

/**
 * Study groups as its own tab: sign in with Google, then create a group, join one by code,
 * or see the month's ranking. Nothing else in the app needs an account.
 */
public class GroupsFragment extends Fragment {

    private LinearLayout column;
    private Prefs prefs;
    private String groupId = "";

    private final ActivityResultLauncher<Intent> signIn = registerForActivityResult(
            new ActivityResultContracts.StartActivityForResult(), result -> {
                if (getContext() == null) {
                    return;
                }
                GoogleSignInAccount account = GoogleSignIn.getLastSignedInAccount(requireContext());
                if (account == null) {
                    return;
                }
                com.google.android.gms.tasks.Task<?> task = Cloud.signInWithAccount(account);
                if (task == null) {
                    toast(getString(R.string.groups_signin_failed));
                    return;
                }
                task.addOnSuccessListener(x -> {
                    toast(getString(R.string.groups_signed_in, account.getEmail()));
                    build();
                }).addOnFailureListener(e -> toast(getString(R.string.groups_signin_failed)));
            });

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        LinearLayout root = new LinearLayout(requireContext());
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(ContextCompat.getColor(requireContext(), R.color.bg));

        // Same brand row every other tab opens with: logo mark + wordmark.
        LinearLayout header = new LinearLayout(requireContext());
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(android.view.Gravity.CENTER_VERTICAL);
        header.setPadding(dp(16), dp(14), dp(16), dp(10));

        android.widget.ImageView mark = new android.widget.ImageView(requireContext());
        mark.setImageResource(R.drawable.logo_mark);
        LinearLayout.LayoutParams markParams =
                new LinearLayout.LayoutParams(dp(28), dp(28));
        header.addView(mark, markParams);

        TextView title = new TextView(requireContext(), null, 0, R.style.Text_Wordmark);
        title.setText(getString(R.string.groups_title));
        LinearLayout.LayoutParams titleParams =
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        titleParams.setMarginStart(dp(10));
        header.addView(title, titleParams);

        root.addView(header, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        ScrollView scroll = new ScrollView(requireContext());
        scroll.setBackgroundColor(ContextCompat.getColor(requireContext(), R.color.bg));
        scroll.setClipToPadding(false);
        scroll.setFillViewport(true);
        column = new LinearLayout(requireContext());
        column.setOrientation(LinearLayout.VERTICAL);
        int pad = dp(16);
        column.setPadding(pad, dp(2), pad, dp(96));
        scroll.addView(column);
        root.addView(scroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        return root;
    }

    @Override
    public void onResume() {
        super.onResume();
        if (column != null) {
            build();
        }
    }

    private void build() {
        if (getContext() == null || column == null) {
            return;
        }
        prefs = new Prefs(requireContext());
        column.removeAllViews();

        if (!Cloud.signedIn()) {
            // A short screen: the explanation and the one action sit in the middle, not stuck
            // under the header.
            column.setGravity(android.view.Gravity.CENTER_VERTICAL);
            TextView note = body(getString(R.string.groups_signin_body));
            note.setGravity(android.view.Gravity.CENTER);
            Button signInButton = googleButton(getString(R.string.groups_signin));
            signInButton.setOnClickListener(v -> signIn.launch(Cloud.signInIntent(requireContext())));
            column.addView(signInButton, centeredButton());
            return;
        }
        column.setGravity(android.view.Gravity.TOP);

        groupId = prefs.cloudGroup();
        if (groupId.isEmpty()) {
            showCreate();
            showJoin();
        } else {
            showGroup();
        }
    }

    private void showCreate() {
        column.addView(createForm(requireContext(), prefs, this::build));
    }

    private void showJoin() {
        column.addView(joinForm(requireContext(), prefs, this::build));
    }

    /** The create-group form: labelled fields, one filled button. Shared with the screenshots. */
    public static LinearLayout createForm(final android.content.Context context, final Prefs prefs,
                                   final Runnable onCreated) {
        LinearLayout form = new LinearLayout(context);
        form.setOrientation(LinearLayout.VERTICAL);
        headingInto(form, context, context.getString(R.string.groups_create));

        final EditText name = fieldInto(form, context, context.getString(R.string.groups_name_label),
                context.getString(R.string.groups_name_example));
        final EditText max = fieldInto(form, context, context.getString(R.string.groups_max_label),
                context.getString(R.string.groups_max_example));
        max.setInputType(InputType.TYPE_CLASS_NUMBER);
        final EditText goal = fieldInto(form, context, context.getString(R.string.groups_goal_label),
                context.getString(R.string.groups_goal_example));
        goal.setInputType(InputType.TYPE_CLASS_TEXT);
        goal.setText(Fmt.hourMinute(DEFAULT_WEEKLY_MINUTES));
        final TextView goalWords = new TextView(context);
        goalWords.setTextSize(13f);
        goalWords.setTextColor(ContextCompat.getColor(context, R.color.accent_soft));
        goalWords.setPadding(Ui.dp(context, 4), Ui.dp(context, 6), Ui.dp(context, 4), 0);
        goalWords.setText(Fmt.durationWords(DEFAULT_WEEKLY_MINUTES));
        goal.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence c, int a, int b, int d) { }
            public void onTextChanged(CharSequence c, int a, int b, int d) { }
            public void afterTextChanged(Editable e) {
                goalWords.setText(Fmt.durationWords(minutesOf(e.toString())));
            }
        });
        AppButton pickGoal = Ui.secondary(context, R.string.groups_goal_pick, 0);
        pickGoal.setOnClickListener(v -> pickDuration(context, minutesOf(goal.getText().toString()),
                minutes -> {
                    goal.setText(Fmt.hourMinute(minutes));
                    goal.setSelection(goal.getText().length());
                }));

        // The box and its label stay together on the reading side, and the row is only as wide
        // as the two of them, so no empty screen-wide gap opens between them.
        LinearLayout publicRow = new LinearLayout(context);
        publicRow.setOrientation(LinearLayout.HORIZONTAL);
        publicRow.setGravity(android.view.Gravity.CENTER_VERTICAL);
        final android.widget.CheckBox isPublic = new android.widget.CheckBox(context);
        isPublic.setText(R.string.groups_public);
        isPublic.setTextColor(ContextCompat.getColor(context, R.color.text_primary));
        publicRow.addView(isPublic, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        form.addView(goalWords, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        form.addView(pickGoal, Ui.actionParams(context));
        form.addView(publicRow, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        AppButton create = Ui.primary(context, R.string.groups_create, R.drawable.ic_plus);
        create.setOnClickListener(v -> {
            String title = name.getText().toString().trim();
            if (title.isEmpty()) {
                Toast.makeText(context, R.string.groups_need_name, Toast.LENGTH_SHORT).show();
                return;
            }
            final int maxMembers = parseNumber(max.getText().toString(), 20);
            final int weekly = minutesOf(goal.getText().toString());
            requireProfile(context, prefs, () -> Cloud.createGroup(context, title,
                            prefs.profileName(), isPublic.isChecked(), maxMembers, weekly)
                    .addOnSuccessListener(ref -> {
                        prefs.setCloudGroup(ref.getId());
                        onCreated.run();
                    })
                    .addOnFailureListener(e -> Toast.makeText(context,
                            R.string.groups_offline, Toast.LENGTH_SHORT).show()));
        });
        form.addView(create, Ui.actionParams(context));
        return form;
    }

    /** The join-by-code form. */
    public static LinearLayout joinForm(final android.content.Context context, final Prefs prefs,
                                 final Runnable onJoined) {
        LinearLayout form = new LinearLayout(context);
        form.setOrientation(LinearLayout.VERTICAL);
        headingInto(form, context, context.getString(R.string.groups_join));

        final EditText code = fieldInto(form, context, context.getString(R.string.groups_code_label),
                context.getString(R.string.groups_code_example));
        AppButton join = Ui.secondary(context, R.string.groups_join, R.drawable.ic_key);
        join.setOnClickListener(v -> {
            String value = code.getText().toString().trim();
            if (value.isEmpty()) {
                return;
            }
            requireProfile(context, prefs, () -> Cloud.findGroupByCode(value)
                    .addOnSuccessListener(doc -> {
                        if (doc == null || !doc.exists()) {
                            Toast.makeText(context, R.string.groups_code_missing,
                                    Toast.LENGTH_SHORT).show();
                            return;
                        }
                        Cloud.joinGroup(context, doc, prefs.profileName(), 0L)
                                .addOnSuccessListener(x -> {
                                    prefs.setCloudGroup(doc.getId());
                                    onJoined.run();
                                })
                                .addOnFailureListener(e -> Toast.makeText(context,
                                        "full".equals(e.getMessage())
                                                ? R.string.groups_full : R.string.groups_offline,
                                        Toast.LENGTH_SHORT).show());
                    })
                    .addOnFailureListener(e -> Toast.makeText(context,
                            R.string.groups_offline, Toast.LENGTH_SHORT).show()));
        });
        form.addView(join, Ui.actionParams(context));
        return form;
    }

    /** A weekly goal of ten hours when the field is left empty: a real goal, not zero. */
    static final int DEFAULT_WEEKLY_MINUTES = 600;

    /** Reads "1:30", "90" or "2" into minutes. Small numbers without a colon are hours. */
    static int minutesOf(String raw) {
        if (raw == null) {
            return DEFAULT_WEEKLY_MINUTES;
        }
        String value = Fmt.plainDigits(raw).trim();
        if (value.isEmpty()) {
            return DEFAULT_WEEKLY_MINUTES;
        }
        try {
            if (value.contains(":")) {
                String[] parts = value.split(":");
                int h = Integer.parseInt(parts[0].trim());
                int m = parts.length > 1 && !parts[1].trim().isEmpty()
                        ? Integer.parseInt(parts[1].trim()) : 0;
                return Math.max(60, h * 60 + Math.min(59, m));
            }
            int plain = Integer.parseInt(value);
            return Math.max(60, plain <= 24 ? plain * 60 : plain);
        } catch (Exception e) {
            return DEFAULT_WEEKLY_MINUTES;
        }
    }

    /** Hours and minutes, chosen by hand. */
    private static void pickDuration(android.content.Context context, int current,
                                     final OnMinutes onMinutes) {
        LinearLayout box = new LinearLayout(context);
        box.setOrientation(LinearLayout.HORIZONTAL);
        box.setGravity(android.view.Gravity.CENTER);
        int pad = Ui.dp(context, 12);
        box.setPadding(pad, pad, pad, 0);

        final NumberPicker hours = new NumberPicker(context);
        hours.setMinValue(0);
        hours.setMaxValue(23);
        hours.setValue(Math.min(23, current / 60));
        final NumberPicker mins = new NumberPicker(context);
        mins.setMinValue(0);
        mins.setMaxValue(59);
        mins.setValue(current % 60);
        box.addView(hours);
        box.addView(mins);

        new androidx.appcompat.app.AlertDialog.Builder(context)
                .setTitle(R.string.groups_goal_label)
                .setView(box)
                .setPositiveButton(R.string.ok, (d, w) ->
                        onMinutes.on(Math.max(60, hours.getValue() * 60 + mins.getValue())))
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    interface OnMinutes {
        void on(int minutes);
    }

    /** Signed in but no name yet: say so plainly, open the profile, and carry on afterwards. */
    static void requireProfile(final android.content.Context context, final Prefs prefs,
                               final Runnable then) {
        String name = prefs.profileName();
        if (name != null && !name.trim().isEmpty()) {
            then.run();
            return;
        }
        Toast.makeText(context, R.string.groups_need_profile, Toast.LENGTH_LONG).show();
        if (!(context instanceof android.app.Activity)) {
            return;
        }
        androidx.appcompat.app.AlertDialog dialog =
                ProfileSheet.show((android.app.Activity) context);
        if (dialog != null) {
            dialog.setOnDismissListener(d -> {
                prefs.setProfileAsked(true);
                String after = prefs.profileName();
                if (after != null && !after.trim().isEmpty()) {
                    then.run();
                }
            });
        }
    }

    private static void headingInto(LinearLayout parent, android.content.Context context,
                                    String text) {
        TextView view = new TextView(context);
        view.setText(text);
        view.setTextSize(18f);
        view.setTypeface(Typeface.DEFAULT_BOLD);
        view.setTextColor(ContextCompat.getColor(context, R.color.text_primary));
        view.setPadding(0, Ui.dp(context, 12), 0, Ui.dp(context, 6));
        parent.addView(view);
    }

    /** A field with a real label above it and the example kept as the hint inside. */
    public static EditText fieldInto(LinearLayout parent, android.content.Context context,
                              String label, String hint) {
        TextView caption = new TextView(context);
        caption.setText(label);
        caption.setTextSize(13f);
        caption.setTextColor(ContextCompat.getColor(context, R.color.text_secondary));
        caption.setPadding(Ui.dp(context, 4), Ui.dp(context, 12), Ui.dp(context, 4),
                Ui.dp(context, 4));
        parent.addView(caption);

        EditText edit = new EditText(context);
        edit.setBackgroundResource(R.drawable.bg_input);
        edit.setPadding(Ui.dp(context, 14), Ui.dp(context, 12), Ui.dp(context, 14),
                Ui.dp(context, 12));
        edit.setTextColor(ContextCompat.getColor(context, R.color.text_primary));
        edit.setHintTextColor(ContextCompat.getColor(context, R.color.text_secondary));
        edit.setSingleLine(true);
        edit.setTextSize(15f);
        // set last: a single-line field can drop a hint that was set before it
        edit.setHint(hint);
        parent.addView(edit);
        return edit;
    }

    private static int parseNumber(String value, int fallback) {
        try {
            return Integer.parseInt(value.trim());
        } catch (Exception e) {
            return fallback;
        }
    }

    private void showGroup() {
        Cloud.group(groupId).addOnSuccessListener(doc -> {
            if (getContext() == null || column == null) {
                return;
            }
            column.removeAllViews();
            heading(getString(R.string.groups_title));
            String name = doc.getString("name");
            String code = doc.getString("inviteCode");
            body(name == null ? groupId : name);
            if (code != null) {
                body(getString(R.string.groups_code_is, code));
            }
            AppButton leave = Ui.secondary(requireContext(), R.string.groups_leave, 0);
            leave.setOnClickListener(v -> {
                Cloud.leaveGroup(groupId);
                prefs.setCloudGroup("");
                groupId = "";
                build();
            });
            column.addView(leave, Ui.actionParams(requireContext()));
            showRanking(doc);
        }).addOnFailureListener(e -> {
            if (getContext() == null || column == null) {
                return;
            }
            heading(getString(R.string.groups_title));
            body(getString(R.string.groups_offline));
            AppButton back = Ui.secondary(requireContext(), R.string.groups_back, 0);
            back.setOnClickListener(v -> {
                prefs.setCloudGroup("");
                groupId = "";
                build();
            });
            column.addView(back, Ui.actionParams(requireContext()));
        });
    }

    private void showRanking(DocumentSnapshot group) {
        int goal = group.contains("weeklyGoalMinutes")
                ? ((Number) group.get("weeklyGoalMinutes")).intValue() : 600;
        heading(getString(R.string.groups_ranking));
        final LinearLayout rows = new LinearLayout(requireContext());
        rows.setOrientation(LinearLayout.VERTICAL);
        column.addView(rows);
        Cloud.membersQuery(groupId).get().addOnSuccessListener(snapshot -> {
            if (getContext() == null) {
                return;
            }
            rows.removeAllViews();
            List<Cloud.RankRow> rank = Cloud.rank(snapshot, goal);
            if (rank.isEmpty()) {
                body(getString(R.string.groups_empty));
                return;
            }
            int place = 1;
            String ownerUid = group.getString("ownerUid");
            for (Cloud.RankRow row : rank) {
                row.isOwner = ownerUid != null && ownerUid.equals(row.uid);
                rows.addView(rankRow(requireContext(), row, place, isDeveloper(row)));
                place++;
            }
        }).addOnFailureListener(e -> body(getString(R.string.groups_offline)));
    }

    // ------------------------------------------------------------- helpers

    private long monthMinutes() {
        LocalDate today = LocalDate.now();
        ZoneId zone = ZoneId.systemDefault();
        long from = today.withDayOfMonth(1).atStartOfDay(zone).toInstant().toEpochMilli();
        long to = today.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli();
        return Db.get(requireContext()).totalBetween(from, to) / 60_000L;
    }

    private int parse(String raw, int fallback) {
        try {
            int value = Integer.parseInt(raw.trim());
            return value <= 0 ? fallback : value;
        } catch (Exception e) {
            return fallback;
        }
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private void heading(String text) {
        TextView view = new TextView(requireContext());
        view.setText(text);
        view.setTextSize(18f);
        view.setTypeface(Typeface.DEFAULT_BOLD);
        view.setTextColor(ContextCompat.getColor(requireContext(), R.color.text_primary));
        view.setPadding(0, dp(12), 0, dp(6));
        column.addView(view);
    }

    private TextView body(String text) {
        TextView view = new TextView(requireContext());
        view.setText(text);
        view.setTextSize(14f);
        view.setLineSpacing(dp(4), 1f);
        view.setTextColor(ContextCompat.getColor(requireContext(), R.color.text_secondary));
        view.setPadding(0, dp(4), 0, dp(4));
        column.addView(view);
        return view;
    }

    /** A real app button: brand fill, rounded, the Google mark on the start side, text centred. */
    private Button googleButton(String label) {
        com.google.android.material.button.MaterialButton button =
                new com.google.android.material.button.MaterialButton(requireContext(), null,
                        R.style.Button_Studamic_Primary);
        button.setText(label);
        button.setAllCaps(false);
        button.setGravity(android.view.Gravity.CENTER);
        button.setInsetTop(0);
        button.setInsetBottom(0);
        // The mark sits on the left, exactly as asked, whatever the layout direction.
        button.setCompoundDrawablesWithIntrinsicBounds(R.drawable.ic_google, 0, 0, 0);
        button.setCompoundDrawablePadding(dp(10));
        button.setPadding(dp(26), 0, dp(26), 0);
        button.setMinimumWidth(0);
        button.setMinWidth(0);
        return button;
    }

    /** True for the developer account, taken from the build config, never from the display name. */
    private boolean isDeveloper(Cloud.RankRow row) {
        String developer = BuildConfig.DEV_EMAIL == null ? "" : BuildConfig.DEV_EMAIL.trim();
        if (developer.isEmpty()) {
            return false;
        }
        if (row.email != null && row.email.trim().equalsIgnoreCase(developer)) {
            return true;
        }
        // Older member records carry no email: the signed-in developer still gets the badge.
        return (row.email == null || row.email.isEmpty())
                && developer.equalsIgnoreCase(Cloud.email())
                && row.uid != null && row.uid.equals(Cloud.uid());
    }

    /**
     * One ranking line: round picture, place and numbers, and for the developer a gold frame
     * around the picture, a gold name and the crown badge.
     */
    public static LinearLayout rankRow(android.content.Context context, Cloud.RankRow row,
                                       int place, boolean developer) {
        float density = context.getResources().getDisplayMetrics().density;
        int gap = Math.round(8 * density);
        String name = row.name == null || row.name.isEmpty() ? "—" : row.name;
        String studying = row.studying ? " ● " + context.getString(R.string.groups_studying) : "";
        String label = context.getString(R.string.groups_row, place, name,
                row.minutes / 60, row.goalPercent) + studying;

        LinearLayout line = new LinearLayout(context);
        line.setOrientation(LinearLayout.HORIZONTAL);
        line.setGravity(android.view.Gravity.CENTER_VERTICAL);
        line.setPadding(0, gap, 0, gap);

        int size = Math.round(36 * density);
        FramedAvatarView avatar = new FramedAvatarView(context);
        avatar.setPhoto(row.photo, name);
        boolean mine = row.uid != null && row.uid.equals(Cloud.uid());
        if (developer) {
            // The developer's gold frame stays on his line whatever his toggle says.
            avatar.setFrame(com.studamic.app.util.Frames.DEV);
        } else if (mine) {
            // His own screen always shows the frame he picked.
            avatar.setFrame(new Prefs(context).frameId());
        } else if (row.showFrame && row.frame != null && !row.frame.isEmpty()
                && !com.studamic.app.util.Frames.DEV.equals(row.frame)) {
            avatar.setFrame(row.frame);
        } else {
            avatar.setFrame(com.studamic.app.util.Frames.NONE);
        }
        LinearLayout.LayoutParams avatarParams = new LinearLayout.LayoutParams(size, size);
        avatarParams.setMarginEnd(gap);
        line.addView(avatar, avatarParams);

        TextView text = new TextView(context);
        android.text.SpannableString styled = new android.text.SpannableString(label);
        if (developer) {
            int start = label.indexOf(name);
            if (start >= 0) {
                styled.setSpan(new android.text.style.ForegroundColorSpan(
                                ContextCompat.getColor(context, R.color.dev_gold)),
                        start, start + name.length(),
                        android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            }
        }
        text.setText(styled);
        text.setTextColor(ContextCompat.getColor(context, R.color.text_primary));
        text.setTextSize(14f);

        // The name and the owner label sit together, so the label reads as part of the name.
        LinearLayout nameRow = new LinearLayout(context);
        nameRow.setOrientation(LinearLayout.HORIZONTAL);
        nameRow.setGravity(android.view.Gravity.CENTER_VERTICAL);
        nameRow.addView(text, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        if (row.isOwner) {
            LinearLayout.LayoutParams pillParams = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            pillParams.setMarginStart(Math.round(6 * density));
            nameRow.addView(ownerPill(context, density), pillParams);
        }
        line.addView(nameRow, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        if (developer) {
            line.addView(badge(context, density));
        }
        return line;
    }

    /** The person who made the group, marked beside their name. They are a member like anyone. */
    private static LinearLayout ownerPill(android.content.Context context, float density) {
        int gap = Math.round(6 * density);
        LinearLayout pill = new LinearLayout(context);
        pill.setOrientation(LinearLayout.HORIZONTAL);
        pill.setGravity(android.view.Gravity.CENTER_VERTICAL);
        pill.setBackgroundResource(R.drawable.bg_chip);
        pill.setPadding(gap, Math.round(2 * density), gap, Math.round(2 * density));
        TextView word = new TextView(context);
        word.setText(R.string.groups_owner_badge);
        word.setTextSize(11f);
        word.setTextColor(ContextCompat.getColor(context, R.color.accent_soft));
        pill.addView(word);
        return pill;
    }

    /** The developer badge: a gold crown and the word beside it, on a soft gold pill. */
    private static LinearLayout badge(android.content.Context context, float density) {
        int gap = Math.round(6 * density);
        LinearLayout pill = new LinearLayout(context);
        pill.setOrientation(LinearLayout.HORIZONTAL);
        pill.setGravity(android.view.Gravity.CENTER_VERTICAL);
        pill.setBackgroundResource(R.drawable.bg_badge);
        pill.setPadding(gap, Math.round(2 * density), gap, Math.round(2 * density));

        ImageView crown = new ImageView(context);
        crown.setImageResource(R.drawable.ic_crown);
        pill.addView(crown, new LinearLayout.LayoutParams(
                Math.round(13 * density), Math.round(13 * density)));

        TextView word = new TextView(context);
        word.setText(R.string.dev_badge);
        word.setTextSize(11f);
        word.setTypeface(Typeface.DEFAULT_BOLD);
        word.setTextColor(ContextCompat.getColor(context, R.color.dev_gold));
        LinearLayout.LayoutParams wordParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        wordParams.setMarginStart(Math.round(3 * density));
        pill.addView(word, wordParams);
        return pill;
    }

    private LinearLayout.LayoutParams centeredButton() {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, dp(52));
        params.gravity = android.view.Gravity.CENTER_HORIZONTAL;
        params.topMargin = dp(20);
        return params;
    }

    private EditText field(String label, String hint) {
        TextView caption = new TextView(requireContext());
        caption.setText(label);
        caption.setTextSize(13f);
        caption.setTextColor(ContextCompat.getColor(requireContext(), R.color.text_secondary));
        caption.setPadding(dp(4), dp(12), dp(4), dp(4));
        column.addView(caption);

        EditText edit = new EditText(requireContext());
        edit.setBackgroundResource(R.drawable.bg_input);
        edit.setPadding(dp(14), dp(12), dp(14), dp(12));
        edit.setHint(hint);
        edit.setTextColor(ContextCompat.getColor(requireContext(), R.color.text_primary));
        edit.setHintTextColor(ContextCompat.getColor(requireContext(), R.color.text_secondary));
        edit.setSingleLine(true);
        column.addView(edit);
        return edit;
    }

    private void toast(String text) {
        if (getContext() != null) {
            Toast.makeText(requireContext(), text, Toast.LENGTH_SHORT).show();
        }
    }
}
