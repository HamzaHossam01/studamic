package com.studamic.app.ui;

import android.content.Context;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import com.google.firebase.firestore.DocumentSnapshot;
import com.studamic.app.R;
import com.studamic.app.cloud.Cloud;
import com.studamic.app.data.Prefs;

import java.util.ArrayList;
import java.util.List;

/**
 * Everything the owner answered when the group was made, on one screen they can change again:
 * the name, how many people fit, the weekly goal, whether the group is listed, the join code,
 * who is in it, and who owns it. Nothing is removed and nothing new is invented.
 */
public class GroupSettingsActivity extends StudamicActivity {

    public static final String EXTRA_GROUP = "group";

    private String gid = "";
    private Prefs prefs;
    private String inviteCode = "";
    private String groupName = "";
    private int maxMembers = 20;
    private int weeklyMinutes = GroupsFragment.DEFAULT_WEEKLY_MINUTES;
    private boolean isPublic;
    private Form form;
    /** uid, name — everyone in the group, the owner included. */
    private final List<String[]> members = new ArrayList<>();

    @Override
    protected void attachBaseContext(android.content.Context base) {
        super.attachBaseContext(com.studamic.app.util.AppLocale.wrap(base));
    }

    @Override
    protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        prefs = new Prefs(this);
        gid = getIntent() == null ? "" : getIntent().getStringExtra(EXTRA_GROUP);
        if (gid == null) {
            gid = "";
        }

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Tok.color(R.attr.tok_surface));
        root.addView(header());

        ScrollView scroll = new ScrollView(this);
        scroll.setClipToPadding(false);
        scroll.setFillViewport(true);
        LinearLayout column = new LinearLayout(this);
        column.setOrientation(LinearLayout.VERTICAL);
        int pad = Ui.dp(this, 16);
        column.setPadding(pad, 0, pad, Ui.dp(this, 40));
        scroll.addView(column, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        root.addView(scroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        setContentView(root);

        // The form is on screen from the first frame, filled as soon as the group is read.
        form = formInto(this, values(), actions());
        column.addView(form.root);

        if (gid.isEmpty()) {
            finish();
            return;
        }
        load();
    }

    /** The same brand row every screen opens with, with the way back on the reading side. */
    private View header() {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        int pad = Ui.dp(this, 16);
        row.setPadding(pad, Ui.dp(this, 12), pad, Ui.dp(this, 8));

        ImageButton back = new ImageButton(this);
        back.setImageResource(R.drawable.ic_chevron_left);
        back.setBackground(null);
        back.setColorFilter(Tok.color(R.attr.tok_ink_primary));
        back.setContentDescription(getString(R.string.groups_back));
        boolean rtl = getResources().getConfiguration().getLayoutDirection()
                == View.LAYOUT_DIRECTION_RTL;
        if (rtl) {
            back.setScaleX(-1f);
        }
        back.setOnClickListener(v -> finish());
        row.addView(back, new LinearLayout.LayoutParams(Ui.dp(this, 40), Ui.dp(this, 40)));

        TextView title = new TextView(this);
        title.setText(R.string.groups_settings_title);
        title.setTextSize(18f);
        title.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        title.setTextColor(Tok.color(R.attr.tok_ink_primary));
        LinearLayout.LayoutParams params =
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        params.setMarginStart(Ui.dp(this, 8));
        row.addView(title, params);
        return row;
    }

    private void load() {
        Cloud.group(gid).addOnSuccessListener(doc -> {
            if (isFinishing() || isDestroyed()) {
                return;
            }
            if (!Cloud.uid().equals(doc.getString("ownerUid"))) {
                // The gear is only drawn for the owner; this is the guard behind it.
                Toast.makeText(this, R.string.groups_settings_owner_only, Toast.LENGTH_LONG).show();
                finish();
                return;
            }
            groupName = doc.getString("name") == null ? "" : doc.getString("name");
            inviteCode = doc.getString("inviteCode") == null ? "" : doc.getString("inviteCode");
            if (doc.contains("maxMembers")) {
                maxMembers = ((Number) doc.get("maxMembers")).intValue();
            }
            if (doc.contains("weeklyGoalMinutes")) {
                weeklyMinutes = ((Number) doc.get("weeklyGoalMinutes")).intValue();
            }
            isPublic = Boolean.TRUE.equals(doc.get("isPublic"));
            bind(values());
            loadMembers();
        }).addOnFailureListener(e -> {
            Toast.makeText(this, R.string.groups_offline, Toast.LENGTH_LONG).show();
            finish();
        });
    }

    /** What the screen shows, gathered in one place so the same builder can be checked alone. */
    private Values values() {
        Values values = new Values();
        values.name = groupName;
        values.code = inviteCode;
        values.max = maxMembers;
        values.weekly = weeklyMinutes;
        values.listed = isPublic;
        values.members.addAll(members);
        values.myUid = Cloud.signedIn() ? Cloud.uid() : "";
        return values;
    }

    private void bind(Values values) {
        if (form == null) {
            return;
        }
        form.name.setText(values.name);
        form.max.setText(String.valueOf(values.max));
        form.goal.setText(Fmt.hourMinute(values.weekly));
        form.listed.setChecked(values.listed);
        form.codeValue.setText(values.code);
        fillMembers(values);
    }

    private Actions actions() {
        return new Actions() {
            @Override
            public void save(String name, String max, String goal, boolean listed) {
                GroupSettingsActivity.this.save(name, max, goal, listed);
            }

            @Override
            public void newCode() {
                GroupSettingsActivity.this.newCode();
            }

            @Override
            public void remove(String[] member) {
                confirmRemove(member);
            }

            @Override
            public void transfer(String[] member) {
                confirmTransfer(member);
            }

            @Override
            public void delete() {
                confirmDelete();
            }
        };
    }

    private void save(String rawName, String rawMax, String rawGoal, boolean listed) {
        String name = rawName == null ? "" : rawName.trim();
        if (name.isEmpty()) {
            Toast.makeText(this, R.string.groups_need_name, Toast.LENGTH_SHORT).show();
            return;
        }
        int max = 20;
        try {
            max = Integer.parseInt(rawMax == null ? "" : rawMax.trim());
        } catch (Exception ignored) {
            // an empty or unreadable number keeps the default, the same as the create form
        }
        int weekly = GroupsFragment.minutesOf(rawGoal);
        final String savedName = name;
        Cloud.updateGroupSettings(gid, name, listed, max, weekly)
                .addOnSuccessListener(x -> {
                    prefs.rememberGroup(gid, savedName);
                    groupName = savedName;
                    isPublic = listed;
                    Toast.makeText(this, R.string.groups_settings_saved, Toast.LENGTH_SHORT).show();
                    finish();
                })
                .addOnFailureListener(e -> Toast.makeText(this, R.string.groups_settings_failed,
                        Toast.LENGTH_SHORT).show());
    }

    private void newCode() {
        GroupOwnerActions.confirmNewCode(this, this::changeCode);
    }

    private void changeCode() {
        final String old = inviteCode;
        Cloud.regenerateInviteCode(gid, old).addOnSuccessListener(code -> {
            inviteCode = code;
            if (form != null) {
                form.codeValue.setText(code);
            }
            Toast.makeText(this, R.string.groups_settings_code_changed, Toast.LENGTH_SHORT).show();
        }).addOnFailureListener(e -> Toast.makeText(this, R.string.groups_settings_code_failed,
                Toast.LENGTH_SHORT).show());
    }

    private void loadMembers() {
        Cloud.membersQuery(gid).get().addOnSuccessListener(snapshot -> {
            if (isFinishing() || isDestroyed()) {
                return;
            }
            members.clear();
            for (DocumentSnapshot doc : snapshot.getDocuments()) {
                String name = doc.getString("name");
                members.add(new String[]{doc.getId(), name == null ? "" : name});
            }
            // The card behind this screen shows the same number, so it is kept in step here too.
            prefs.setMemberCount(gid, members.size());
            fillMembers(values());
        }).addOnFailureListener(e -> {
            if (isFinishing() || isDestroyed()) {
                return;
            }
            members.clear();
            fillMembers(values());
        });
    }

    private void fillMembers(Values values) {
        if (form == null) {
            return;
        }
        membersInto(this, form.membersBox, values, actions());
    }

    private void confirmRemove(final String[] member) {
        GroupOwnerActions.confirmRemove(this, member[1], () ->
                Cloud.removeMember(gid, member[0])
                        .addOnSuccessListener(x -> {
                            Toast.makeText(this, R.string.groups_settings_removed,
                                    Toast.LENGTH_SHORT).show();
                            loadMembers();
                        })
                        .addOnFailureListener(e -> Toast.makeText(this,
                                R.string.groups_settings_remove_failed,
                                Toast.LENGTH_SHORT).show()));
    }

    private void confirmTransfer(final String[] member) {
        GroupOwnerActions.confirmTransfer(this, member[1], () ->
                Cloud.transferOwnership(gid, member[0], member[1])
                        .addOnSuccessListener(x -> {
                            prefs.setOwnsGroup(gid, false);
                            Toast.makeText(this, R.string.groups_settings_transferred,
                                    Toast.LENGTH_SHORT).show();
                            finish();
                        })
                        .addOnFailureListener(e -> Toast.makeText(this,
                                R.string.groups_settings_transfer_failed,
                                Toast.LENGTH_SHORT).show()));
    }

    private void confirmDelete() {
        GroupOwnerActions.confirmDelete(this, groupName, () -> {
            // A row the rules refuse is remembered here, so the screen can say what is left over
            // instead of claiming everything went when it did not.
            final boolean[] leftover = {false};
            Cloud.deleteGroup(gid, inviteCode, (what, error) -> leftover[0] = true)
                        .addOnSuccessListener(x -> {
                            prefs.setOwnsGroup(gid, false);
                            prefs.forgetGroup(gid);
                            if (gid.equals(prefs.cloudGroup())) {
                                prefs.setCloudGroup("");
                            }
                            Toast.makeText(this, leftover[0]
                                            ? R.string.groups_settings_delete_leftover
                                            : R.string.groups_settings_deleted,
                                    Toast.LENGTH_LONG).show();
                            finish();
                        })
                        .addOnFailureListener(e -> Toast.makeText(this,
                                R.string.groups_settings_delete_failed,
                                Toast.LENGTH_SHORT).show());
        });
    }

    // ------------------------------------------------------------- the screen itself

    /** Everything the screen shows, so the same builder can be filled and checked on its own. */
    static class Values {
        String name = "";
        String code = "";
        String myUid = "";
        int max = 20;
        int weekly = GroupsFragment.DEFAULT_WEEKLY_MINUTES;
        boolean listed;
        final List<String[]> members = new ArrayList<>();
    }

    /** What the buttons do. The screen passes its own, a check passes empty ones. */
    interface Actions {
        void save(String name, String max, String goal, boolean listed);

        void newCode();

        void remove(String[] member);

        void transfer(String[] member);

        void delete();
    }

    /** The views the screen keeps hold of while the group is read and its members load. */
    static class Form {
        LinearLayout root;
        EditText name;
        EditText max;
        EditText goal;
        CheckBox listed;
        TextView codeValue;
        LinearLayout membersBox;
    }

    /**
     * The whole screen, built from plain values: the same four answers the create form asks for,
     * then the join code, the members, the ownership and the end of the group.
     */
    static Form formInto(final Context context, Values values, final Actions actions) {
        Form form = new Form();
        LinearLayout column = new LinearLayout(context);
        column.setOrientation(LinearLayout.VERTICAL);
        form.root = column;

        TextView hint = new TextView(context);
        hint.setText(R.string.groups_settings_hint);
        hint.setTextSize(13f);
        hint.setTextColor(Tok.color(R.attr.tok_ink_label));
        hint.setPadding(Ui.dp(context, 4), Ui.dp(context, 4), Ui.dp(context, 4), 0);
        column.addView(hint);

        form.name = GroupsFragment.fieldInto(column, context,
                context.getString(R.string.groups_name_label),
                context.getString(R.string.groups_name_example));
        form.name.setText(values.name);

        form.max = GroupsFragment.fieldInto(column, context,
                context.getString(R.string.groups_max_label),
                context.getString(R.string.groups_max_example));
        form.max.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
        form.max.setText(String.valueOf(values.max));

        form.goal = GroupsFragment.fieldInto(column, context,
                context.getString(R.string.groups_goal_label),
                context.getString(R.string.groups_goal_example));
        form.goal.setText(Fmt.hourMinute(values.weekly));
        final TextView goalWords = new TextView(context);
        goalWords.setTextSize(13f);
        goalWords.setTextColor(Tok.color(R.attr.tok_signal_ink));
        goalWords.setPadding(Ui.dp(context, 4), Ui.dp(context, 6), Ui.dp(context, 4), 0);
        goalWords.setText(Fmt.durationWords(values.weekly));
        form.goal.addTextChangedListener(new android.text.TextWatcher() {
            public void beforeTextChanged(CharSequence c, int a, int b, int d) {
            }

            public void onTextChanged(CharSequence c, int a, int b, int d) {
            }

            public void afterTextChanged(android.text.Editable e) {
                goalWords.setText(Fmt.durationWords(GroupsFragment.minutesOf(e.toString())));
            }
        });
        column.addView(goalWords, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        AppButton pick = Ui.secondary(context, R.string.groups_goal_pick, 0);
        pick.setOnClickListener(v -> GroupsFragment.pickDuration(context,
                GroupsFragment.minutesOf(form.goal.getText().toString()), minutes -> {
                    form.goal.setText(Fmt.hourMinute(minutes));
                    form.goal.setSelection(form.goal.getText().length());
                }));
        column.addView(pick, Ui.actionParams(context));

        form.listed = new CheckBox(context);
        form.listed.setText(R.string.groups_public);
        form.listed.setTextColor(Tok.color(R.attr.tok_ink_primary));
        form.listed.setChecked(values.listed);
        column.addView(form.listed, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        AppButton save = Ui.primary(context, R.string.groups_settings_save, 0);
        save.setOnClickListener(v -> actions.save(form.name.getText().toString(),
                form.max.getText().toString(), form.goal.getText().toString(),
                form.listed.isChecked()));
        column.addView(save, Ui.actionParams(context));

        GroupsFragment.headingInto(column, context, context.getString(R.string.groups_settings_code));
        form.codeValue = new TextView(context);
        form.codeValue.setTextSize(22f);
        form.codeValue.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        form.codeValue.setTextColor(Tok.color(R.attr.tok_ink_primary));
        form.codeValue.setPadding(Ui.dp(context, 4), Ui.dp(context, 2), Ui.dp(context, 4), 0);
        form.codeValue.setText(values.code);

        // The code with its own «نسخ» beside it: one tap puts it on the clipboard, and the button
        // says so for a moment instead of leaving him wondering whether it worked.
        LinearLayout codeRow = new LinearLayout(context);
        codeRow.setOrientation(LinearLayout.HORIZONTAL);
        codeRow.setGravity(Gravity.CENTER_VERTICAL);
        codeRow.addView(form.codeValue, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        final AppButton copy = Ui.secondary(context, R.string.groups_settings_copy,
                R.drawable.ic_copy);
        copy.setTag("group_code_copy");
        copy.setOnClickListener(v -> {
            copyCode(context, form.codeValue.getText().toString());
            copy.setText(R.string.groups_settings_copied);
            copy.postDelayed(() -> copy.setText(R.string.groups_settings_copy), 1400L);
        });
        LinearLayout.LayoutParams copyParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        copyParams.setMarginStart(Ui.dp(context, 10));
        codeRow.addView(copy, copyParams);
        column.addView(codeRow);

        AppButton newCode = Ui.secondary(context, R.string.groups_settings_new_code, 0);
        newCode.setOnClickListener(v -> actions.newCode());
        column.addView(newCode, Ui.actionParams(context));

        GroupsFragment.headingInto(column, context,
                context.getString(R.string.groups_settings_members));
        form.membersBox = new LinearLayout(context);
        form.membersBox.setOrientation(LinearLayout.VERTICAL);
        column.addView(form.membersBox);

        membersInto(context, form.membersBox, values, actions);

        AppButton delete = Ui.secondary(context, R.string.groups_settings_delete, 0);
        delete.setOnClickListener(v -> actions.delete());
        LinearLayout.LayoutParams deleteParams = Ui.actionParams(context);
        deleteParams.topMargin = Ui.dp(context, 24);
        column.addView(delete, deleteParams);
        return form;
    }

    /** Puts the join code on the clipboard, and says so. */
    static void copyCode(Context context, String code) {
        if (context == null || code == null || code.trim().isEmpty()) {
            return;
        }
        try {
            android.content.ClipboardManager clipboard =
                    (android.content.ClipboardManager) context.getSystemService(
                            Context.CLIPBOARD_SERVICE);
            if (clipboard != null) {
                clipboard.setPrimaryClip(android.content.ClipData.newPlainText(
                        context.getString(R.string.groups_settings_code), code.trim()));
            }
            Toast.makeText(context, R.string.groups_settings_copied, Toast.LENGTH_SHORT).show();
        } catch (Throwable ignored) {
            // a clipboard that refuses is never worth a crash
        }
    }

    /** The member list: each person with the two things the owner can do about them, side by side. */
    static void membersInto(Context context, LinearLayout membersBox,
                            Values values, Actions actions) {
        membersBox.removeAllViews();
        List<String[]> sorted = new ArrayList<>(values.members);
        sorted.sort((a, b) -> {
            boolean mineA = a[0].equals(values.myUid);
            boolean mineB = b[0].equals(values.myUid);
            if (mineA != mineB) {
                return mineA ? -1 : 1;
            }
            return a[1].compareToIgnoreCase(b[1]);
        });
        boolean anyOther = false;
        for (String[] member : sorted) {
            boolean me = member[0].equals(values.myUid);
            if (!me) {
                anyOther = true;
            }
            final String[] target = member;
            membersBox.addView(memberRow(context, member[1], me,
                    me ? null : () -> actions.remove(target),
                    me ? null : () -> actions.transfer(target)));
        }
        if (!anyOther) {
            membersBox.addView(emptyNote(context));
        }
    }

    private static TextView emptyNote(Context context) {
        TextView empty = new TextView(context);
        empty.setText(R.string.groups_settings_members_empty);
        empty.setTextSize(13f);
        empty.setTextColor(Tok.color(R.attr.tok_ink_label));
        empty.setPadding(Ui.dp(context, 4), Ui.dp(context, 6), Ui.dp(context, 4), 0);
        return empty;
    }

    /** One person: their name, then «شيل» and «نقل» beside it. His own row carries neither. */
    static View memberRow(Context context, String name, boolean me,
                          final Runnable remove, final Runnable transfer) {
        LinearLayout row = new LinearLayout(context);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setBackgroundResource(R.drawable.bg_row);
        row.setPadding(Ui.dp(context, 14), Ui.dp(context, 10), Ui.dp(context, 14),
                Ui.dp(context, 10));
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        params.topMargin = Ui.dp(context, 6);
        row.setLayoutParams(params);

        TextView label = new TextView(context);
        label.setText(me ? context.getString(R.string.groups_settings_you, name) : name);
        label.setTextSize(15f);
        // the name reads from the row's own start, so it never runs under the action beside it
        boolean rtlRow = context.getResources().getConfiguration().getLayoutDirection()
                == View.LAYOUT_DIRECTION_RTL;
        label.setGravity(rtlRow ? Gravity.RIGHT : Gravity.LEFT);
        label.setSingleLine(true);
        label.setEllipsize(android.text.TextUtils.TruncateAt.END);
        label.setTextColor(Tok.color(R.attr.tok_ink_primary));
        row.addView(label, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        if (!me) {
            if (remove != null) {
                row.addView(rowLink(context, R.string.groups_settings_remove, remove));
            }
            if (transfer != null) {
                row.addView(rowLink(context, R.string.groups_settings_transfer_short, transfer));
            }
        }
        return row;
    }

    private static TextView rowLink(Context context, int label, final Runnable action) {
        TextView link = new TextView(context);
        link.setText(label);
        link.setTextAppearance(context, R.style.S_ShareLink);
        link.setGravity(Gravity.CENTER_VERTICAL);
        link.setPadding(Ui.dp(context, 12), Ui.dp(context, 6), 0, Ui.dp(context, 6));
        link.setOnClickListener(v -> action.run());
        return link;
    }
}
