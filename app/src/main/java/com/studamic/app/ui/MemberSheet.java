package com.studamic.app.ui;

import android.app.Activity;
import android.content.Context;
import android.graphics.Typeface;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import androidx.appcompat.app.AlertDialog;
import androidx.core.content.ContextCompat;

import com.studamic.app.R;
import com.studamic.app.ui.Tok;
import com.studamic.app.util.Calls;

/**
 * A member's profile, opened by tapping their line in the group. It answers the two questions
 * the ranking raises: how much this person really studies, and what they have earned. The invite
 * to study sits beside their name, because that is the one thing you want to do after reading it.
 */
public final class MemberSheet {

    /** Everything the sheet shows about one member. Built from the account's numbers. */
    public static class Member {
        public String uid = "";
        public String name = "";
        public String handle = "";
        public String photo;
        public int studentType;
        public long todayMs;
        public long monthMs;
        public boolean muted;
        public boolean self;
        public AchievementBlocks.Person person = new AchievementBlocks.Person();
    }

    /**
     * What the group's owner can do about this person from here: take them out, or hand the group
     * over to them. Both ask first. Anyone who is not the owner passes nothing.
     */
    public interface OwnerActions {
        void remove();

        void transfer();
    }

    private MemberSheet() {
    }

    /** A member's profile from their line in the group ranking, which already carries it all. */
    public static Member fromRow(com.studamic.app.cloud.Cloud.RankRow row) {
        Member member = new Member();
        member.uid = row.uid == null ? "" : row.uid;
        member.name = row.name == null ? "" : row.name;
        member.handle = row.handle == null ? "" : row.handle;
        member.photo = row.photo;
        member.studentType = row.studentType;
        member.todayMs = row.dayMinutes * 60_000L;
        member.monthMs = row.minutes * 60_000L;
        member.self = row.uid != null && row.uid.equals(com.studamic.app.cloud.Cloud.uid());
        AchievementBlocks.Person person = new AchievementBlocks.Person();
        person.lifetimeMs = row.lifetimeMs;
        person.answered = row.answered;
        person.points = row.points;
        // Only the counts travel with a member, never their day-by-day history, so the daily
        // block shows how often each step was reached and no "today" mark for other people.
        int[] counts = new int[com.studamic.app.util.DailyBadges.count()];
        if (row.dayCounts != null) {
            for (int i = 0; i < counts.length; i++) {
                Long times = row.dayCounts.get("d" + com.studamic.app.util.DailyBadges.HOURS[i]);
                counts[i] = times == null ? 0 : times.intValue();
            }
        }
        person.dayCounts = counts;
        member.person = person;
        return member;
    }

    /** The sheet itself, apart from any window, so it can be looked at on its own. */
    public static View build(Context ctx, Member member, View.OnClickListener onInvite) {
        return build(ctx, member, onInvite, null);
    }

    /** The same sheet, with the owner's two actions at the end for a member who is not him. */
    public static View build(Context ctx, Member member, View.OnClickListener onInvite,
                             OwnerActions owner) {
        ScrollView scroll = new ScrollView(ctx);
        scroll.setBackgroundColor(Tok.color(R.attr.tok_surface));
        LinearLayout list = new LinearLayout(ctx);
        list.setOrientation(LinearLayout.VERTICAL);
        int pad = Ui.dp(ctx, 16);
        list.setPadding(pad, pad, pad, pad);
        scroll.addView(list);

        LinearLayout header = new LinearLayout(ctx);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        // The row must span the sheet: a weighted column inside a wrap-content row is measured
        // at zero width, which is what hid the name.
        list.addView(header, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));

        int avatarSize = Ui.dp(ctx, 54);
        FramedAvatarView avatar = new FramedAvatarView(ctx);
        avatar.setPhoto(member.photo, member.name);
        LinearLayout.LayoutParams avatarParams = new LinearLayout.LayoutParams(avatarSize, avatarSize);
        avatarParams.setMarginEnd(Ui.dp(ctx, 12));
        header.addView(avatar, avatarParams);

        LinearLayout names = new LinearLayout(ctx);
        names.setOrientation(LinearLayout.VERTICAL);
        header.addView(names, new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        LinearLayout nameRow = new LinearLayout(ctx);
        nameRow.setOrientation(LinearLayout.HORIZONTAL);
        nameRow.setGravity(Gravity.CENTER_VERTICAL);
        names.addView(nameRow, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT));

        TextView name = new TextView(ctx);
        name.setText(member.name);
        name.setTextSize(17f);
        name.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        name.setTextColor(Tok.color(R.attr.tok_ink_primary));
        name.setSingleLine(true);
        name.setEllipsize(android.text.TextUtils.TruncateAt.END);
        // The name takes only what it needs, so the title badge sits immediately after it. A very
        // long name is cut short rather than pushing the badge to the far edge.
        name.setMaxWidth(Ui.dp(ctx, 190));
        nameRow.addView(name, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT));

        if (member.person != null && member.person.answered > 0) {
            // The title is a small badge beside the name, never a second line.
            TextView badge = new TextView(ctx);
            badge.setText(Calls.titleRes());
            badge.setTextSize(12f);
            badge.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
            badge.setTextColor(android.graphics.Color.WHITE);
            badge.setBackgroundResource(R.drawable.bg_chip_on);
            badge.setPadding(Ui.dp(ctx, 8), Ui.dp(ctx, 3), Ui.dp(ctx, 8), Ui.dp(ctx, 3));
            badge.setSingleLine(true);
            LinearLayout.LayoutParams badgeParams = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT);
            badgeParams.setMarginStart(Ui.dp(ctx, 8));
            nameRow.addView(badge, badgeParams);
        }

        String[] types = ctx.getResources().getStringArray(R.array.student_types);
        int type = member.studentType >= 0 && member.studentType < types.length
                ? member.studentType : 0;
        TextView typeView = new TextView(ctx);
        typeView.setText(types[type]);
        typeView.setTextSize(12f);
        typeView.setTextColor(Tok.color(R.attr.tok_ink_label));
        typeView.setPadding(0, Ui.dp(ctx, 3), 0, 0);
        names.addView(typeView);

        // The invite sits on its own full-width row: it is the one action on this screen, and a
        // wide button beside a long name squeezes the name to nothing on a narrow phone.
        if (!member.self) {
            AppButton invite = Ui.primary(ctx, R.string.call_button, 0);
            invite.setEnabled(!member.muted);
            if (member.muted) {
                invite.setAlpha(0.5f);
            } else if (onInvite != null) {
                invite.setOnClickListener(onInvite);
            }
            LinearLayout.LayoutParams inviteParams = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(ctx, 52));
            inviteParams.topMargin = Ui.dp(ctx, 14);
            list.addView(invite, inviteParams);
        }

        if (member.muted) {
            TextView muted = new TextView(ctx);
            muted.setText(R.string.call_muted);
            muted.setTextSize(11f);
            muted.setTextColor(Tok.color(R.attr.tok_ink_label));
            muted.setPadding(0, Ui.dp(ctx, 8), 0, 0);
            list.addView(muted);
        }

        // The two numbers a member is judged by, side by side and impossible to confuse.
        LinearLayout stats = new LinearLayout(ctx);
        stats.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams statsParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        statsParams.topMargin = Ui.dp(ctx, 14);
        statsParams.bottomMargin = Ui.dp(ctx, 4);
        list.addView(stats, statsParams);
        stats.addView(stat(ctx, ctx.getString(R.string.call_today_hours),
                        compact(ctx, member.todayMs)),
                new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        stats.addView(stat(ctx, ctx.getString(R.string.call_month_hours),
                        compact(ctx, member.monthMs)),
                new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        AchievementBlocks.Person person = member.person == null
                ? new AchievementBlocks.Person() : member.person;
        AchievementBlocks.ladder(ctx, list, person.lifetimeMs);
        if (person.dayCounts != null) {
            AchievementBlocks.daily(ctx, list, person.dayCounts, null);
        } else {
            AchievementBlocks.daily(ctx, list, person.days);
        }
        AchievementBlocks.calls(ctx, list, person.answered);
        AchievementBlocks.level(ctx, list, person.points);
        AchievementBlocks.subjects(ctx, list, person);
        if (owner != null && !member.self) {
            list.addView(ownerBox(ctx, member, owner));
        }
        return scroll;
    }

    /** «إدارة العضوية»: the two things the owner came here to do, each behind its own question. */
    private static View ownerBox(Context ctx, Member member, final OwnerActions owner) {
        LinearLayout box = new LinearLayout(ctx);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(0, Ui.dp(ctx, 14), 0, 0);

        TextView heading = new TextView(ctx);
        heading.setText(R.string.groups_settings_member_actions);
        heading.setTextSize(13f);
        heading.setTextColor(Tok.color(R.attr.tok_ink_label));
        heading.setPadding(Ui.dp(ctx, 4), 0, Ui.dp(ctx, 4), Ui.dp(ctx, 6));
        box.addView(heading);

        AppButton remove = Ui.secondary(ctx, R.string.groups_settings_remove, 0);
        remove.setOnClickListener(v ->
                GroupOwnerActions.confirmRemove(ctx, member.name, owner::remove));
        box.addView(remove, Ui.actionParams(ctx));

        AppButton transfer = Ui.secondary(ctx, R.string.groups_settings_transfer, 0);
        transfer.setOnClickListener(v ->
                GroupOwnerActions.confirmTransfer(ctx, member.name, owner::transfer));
        box.addView(transfer, Ui.actionParams(ctx));
        return box;
    }

    /** Whole hours stay whole: «٤٦س» rather than «٤٦س ٠٠د». */
    private static String compact(Context ctx, long ms) {
        long minutes = ms / 60_000L;
        if (minutes > 0 && minutes % 60L == 0L) {
            return ctx.getString(R.string.duration_h, Fmt.num(minutes / 60L));
        }
        return Fmt.duration(ms);
    }

    private static View stat(Context ctx, String label, String value) {
        LinearLayout box = new LinearLayout(ctx);
        box.setOrientation(LinearLayout.VERTICAL);
        TextView valueView = new TextView(ctx);
        valueView.setText(value);
        valueView.setTextSize(20f);
        valueView.setSingleLine(true);
        valueView.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        valueView.setTextColor(Tok.color(R.attr.tok_ink_primary));
        box.addView(valueView);
        TextView labelView = new TextView(ctx);
        labelView.setText(label);
        labelView.setTextSize(11f);
        labelView.setTextColor(Tok.color(R.attr.tok_ink_label));
        box.addView(labelView);
        return box;
    }

    public static AlertDialog show(Activity activity, Member member,
                                   View.OnClickListener onInvite) {
        return show(activity, member, onInvite, null);
    }

    public static AlertDialog show(Activity activity, Member member,
                                   View.OnClickListener onInvite, OwnerActions owner) {
        View content = build(activity, member, onInvite, owner);
        AlertDialog dialog = new AlertDialog.Builder(activity)
                .setView(content)
                .setCancelable(true)
                .create();
        dialog.show();
        if (dialog.getWindow() != null) {
            dialog.getWindow().setDimAmount(0.35f);
        }
        return dialog;
    }
}
