package com.studamic.app;

import static org.robolectric.Shadows.shadowOf;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.os.Looper;
import android.view.View;
import android.widget.LinearLayout;

import androidx.core.content.ContextCompat;

import com.studamic.app.cloud.Cloud;
import com.studamic.app.data.Prefs;
import com.studamic.app.ui.GroupsFragment;
import com.studamic.app.ui.Fmt;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

import java.io.File;
import java.io.FileOutputStream;

/** The multi-group screens: his groups, joining by code, switching, and the ranking names. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, qualifiers = "ar-w390dp-h844dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class MultiGroupShots {

    @org.junit.Before
    public void arabicFirst() {
        new Prefs(androidx.test.core.app.ApplicationProvider.getApplicationContext())
                .setLanguageTag("ar");
    }

    private static final String GROUP_A = "شلة المذاكرة";
    private static final String GROUP_B = "ثانوية عامة";

    private void save(View decor, String name) {
        decor.measure(View.MeasureSpec.makeMeasureSpec(1170, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(2532, View.MeasureSpec.AT_MOST));
        int w = Math.max(1, decor.getMeasuredWidth());
        int h = Math.max(1, decor.getMeasuredHeight());
        decor.layout(0, 0, w, h);
        Bitmap bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        bitmap.eraseColor(0xFF0E1013);
        decor.draw(new Canvas(bitmap));
        try (FileOutputStream stream = new FileOutputStream(new File("/tmp/" + name + ".png"))) {
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
        System.out.println("PROBE " + name + " " + w + "x" + h);
    }

    private LinearLayout column(android.content.Context context) {
        LinearLayout box = new LinearLayout(context);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackgroundColor(0xFF0E1013);
        int pad = Math.round(20 * context.getResources().getDisplayMetrics().density);
        box.setPadding(pad, pad, pad, pad);
        return box;
    }

    private void list(android.content.Context context, LinearLayout box, boolean withJoin) {
        box.addView(GroupsFragment.cardsRow(context, GroupsFragment.CARD_GROUPS, 2, w -> { }));
        GroupsFragment.headingInto(box, context, context.getString(R.string.groups_your_groups));
        box.addView(GroupsFragment.groupCardFor(context, GROUP_A,
                context.getString(R.string.groups_card_meta,
                        context.getString(R.string.groups_owner_badge),
                        Fmt.num(6), Fmt.durationWords(720)), true, true, v -> { }));
        box.addView(GroupsFragment.groupCardFor(context, GROUP_B,
                context.getString(R.string.groups_card_meta,
                        context.getString(R.string.groups_role_member),
                        Fmt.num(12), Fmt.durationWords(300)), false, false, v -> { }));
        box.addView(GroupsFragment.groupsActionsRow(context, () -> { }, () -> { }));
        if (withJoin) {
            box.addView(GroupsFragment.joinForm(context, new Prefs(context), () -> { }));
        }
    }

    private Cloud.RankRow row(String uid, String name, String handle, long minutes, boolean owner) {
        Cloud.RankRow row = new Cloud.RankRow();
        row.uid = uid;
        row.name = name;
        row.handle = handle;
        row.minutes = minutes;
        row.goalPercent = (int) Math.min(100, minutes * 100 / 600);
        row.isOwner = owner;
        row.frame = "";
        row.showFrame = false;
        return row;
    }

    @Test
    public void groupsList() {
        MainActivity activity = Robolectric.buildActivity(MainActivity.class).setup().get();
        shadowOf(Looper.getMainLooper()).idle();
        LinearLayout box = column(activity);
        list(activity, box, false);
        save(box, "multi-list-ar");
        save(box, "multi-list-gear-ar");
    }

    @Test
    public void joinByCode() {
        MainActivity activity = Robolectric.buildActivity(MainActivity.class).setup().get();
        shadowOf(Looper.getMainLooper()).idle();
        LinearLayout box = column(activity);
        list(activity, box, true);
        save(box, "multi-join-ar");
    }

    @Test
    public void switchedGroup() {
        MainActivity activity = Robolectric.buildActivity(MainActivity.class).setup().get();
        shadowOf(Looper.getMainLooper()).idle();
        Prefs prefs = new Prefs(activity);
        prefs.rememberGroup("g1", GROUP_A);
        prefs.rememberGroup("g2", GROUP_B);
        prefs.setCloudGroup("g2");
        LinearLayout box = column(activity);
        box.addView(GroupsFragment.switcherView(activity, prefs, "g2", id -> { }, () -> { }));
        GroupsFragment.headingInto(box, activity, GROUP_B);
        box.addView(GroupsFragment.rankRow(activity,
                row("u2", "مريم", null, 540, false), 1, false));
        box.addView(GroupsFragment.rankRow(activity,
                row("u3", "حمزة", null, 480, false), 2, false));
        box.addView(GroupsFragment.rankRow(activity,
                row("u4", "", "User4821", 300, false), 3, false));
        save(box, "multi-switch-ar");
    }

    @Test
    public void leaderboardNames() {
        MainActivity activity = Robolectric.buildActivity(MainActivity.class).setup().get();
        shadowOf(Looper.getMainLooper()).idle();
        LinearLayout box = column(activity);
        GroupsFragment.headingInto(box, activity, GROUP_A);
        box.addView(GroupsFragment.rankRow(activity,
                row("u1", "حمزة", null, 720, true), 1, false));
        box.addView(GroupsFragment.rankRow(activity,
                row("u2", "مريم", null, 540, false), 2, false));
        box.addView(GroupsFragment.rankRow(activity,
                row("u3", "أحمد", null, 420, false), 3, false));
        save(box, "leaderboard-name-ar");
    }

    @Test
    @Config(sdk = 34, qualifiers = "en-w390dp-h844dp-xxhdpi")
    public void groupsListEnglish() {
        Prefs prefs = new Prefs(androidx.test.core.app.ApplicationProvider.getApplicationContext());
        prefs.setLanguageTag("en");
        MainActivity activity = Robolectric.buildActivity(MainActivity.class).setup().get();
        shadowOf(Looper.getMainLooper()).idle();
        LinearLayout box = column(activity);
        GroupsFragment.headingInto(box, activity, activity.getString(R.string.groups_your_groups));
        box.addView(GroupsFragment.groupCardView(activity, "Study crew",
                activity.getString(R.string.groups_card_meta,
                        activity.getString(R.string.groups_owner_badge),
                        Fmt.num(6), Fmt.durationWords(720)), true));
        box.addView(GroupsFragment.groupCardView(activity, "Senior year",
                activity.getString(R.string.groups_card_meta,
                        activity.getString(R.string.groups_role_member),
                        Fmt.num(12), Fmt.durationWords(300)), false));
        box.addView(GroupsFragment.groupsActionsRow(activity, () -> { }, () -> { }));
        box.addView(GroupsFragment.joinForm(activity, prefs, () -> { }));
        save(box, "multi-list-en");
    }

    @Test
    @Config(sdk = 34, qualifiers = "en-w390dp-h844dp-xxhdpi")
    public void leaderboardNamesEnglish() {
        Prefs prefs = new Prefs(androidx.test.core.app.ApplicationProvider.getApplicationContext());
        prefs.setLanguageTag("en");
        MainActivity activity = Robolectric.buildActivity(MainActivity.class).setup().get();
        shadowOf(Looper.getMainLooper()).idle();
        prefs.rememberGroup("g1", "Study crew");
        prefs.rememberGroup("g2", "Senior year");
        prefs.setCloudGroup("g2");
        LinearLayout box = column(activity);
        box.addView(GroupsFragment.switcherView(activity, prefs, "g2", id -> { }, () -> { }));
        GroupsFragment.headingInto(box, activity, "Senior year");
        box.addView(GroupsFragment.rankRow(activity,
                row("u2", "Mariam", null, 540, false), 1, false));
        box.addView(GroupsFragment.rankRow(activity,
                row("u3", "Hamza", null, 480, false), 2, false));
        box.addView(GroupsFragment.rankRow(activity,
                row("u4", "", "User4821", 300, false), 3, false));
        save(box, "leaderboard-name-en");
    }

    private GroupsFragment.BoardRow board(String gid, String name, long minutes, int place) {
        GroupsFragment.BoardRow row = new GroupsFragment.BoardRow();
        row.gid = gid;
        row.name = name;
        row.minutes = minutes;
        row.place = place;
        return row;
    }

    @Test
    public void boardTop() {
        MainActivity activity = Robolectric.buildActivity(MainActivity.class).setup().get();
        shadowOf(Looper.getMainLooper()).idle();
        LinearLayout box = column(activity);
        box.addView(GroupsFragment.cardsRow(activity, GroupsFragment.CARD_GROUPS, 2, w -> { }));
        GroupsFragment.headingInto(box, activity, activity.getString(R.string.groups_board));
        java.util.List<GroupsFragment.BoardRow> rows = new java.util.ArrayList<>();
        rows.add(board("g7", "أبطال الثانوية", 4820, 1));
        rows.add(board("g3", "مذاكرة الليل", 3910, 2));
        GroupsFragment.BoardRow mine = board("g1", GROUP_A, 3440, 3);
        mine.mine = true;
        rows.add(mine);
        rows.add(board("g9", "طلاب هندسة", 2980, 4));
        rows.add(board("g4", "ثانوية عامة", 2210, 5));
        box.addView(GroupsFragment.boardRows(activity, rows, "g1"));
        save(box, "board-top-ar");
    }

    @Test
    public void boardMineOutsideTop() {
        MainActivity activity = Robolectric.buildActivity(MainActivity.class).setup().get();
        shadowOf(Looper.getMainLooper()).idle();
        LinearLayout box = column(activity);
        GroupsFragment.headingInto(box, activity, activity.getString(R.string.groups_board));
        java.util.List<GroupsFragment.BoardRow> rows = new java.util.ArrayList<>();
        rows.add(board("g7", "أبطال الثانوية", 4820, 1));
        rows.add(board("g3", "مذاكرة الليل", 3910, 2));
        rows.add(board("g9", "طلاب هندسة", 2980, 3));
        box.addView(GroupsFragment.boardRows(activity, rows, "g1"));
        android.widget.TextView gap = new android.widget.TextView(activity);
        gap.setText(R.string.groups_board_yours);
        gap.setTextSize(12f);
        gap.setPadding(0, Math.round(10 * activity.getResources().getDisplayMetrics().density), 0, 0);
        gap.setTextColor(ContextCompat.getColor(activity, R.color.text_secondary));
        box.addView(gap);
        GroupsFragment.BoardRow mine = board("g1", GROUP_A, 640, 12);
        mine.mine = true;
        java.util.List<GroupsFragment.BoardRow> one = new java.util.ArrayList<>();
        one.add(mine);
        box.addView(GroupsFragment.boardRows(activity, one, "g1"));
        save(box, "board-mine-ar");
    }

    @Test
    public void boardEmpty() {
        MainActivity activity = Robolectric.buildActivity(MainActivity.class).setup().get();
        shadowOf(Looper.getMainLooper()).idle();
        LinearLayout box = column(activity);
        GroupsFragment.headingInto(box, activity, activity.getString(R.string.groups_board));
        box.addView(GroupsFragment.boardRows(activity,
                new java.util.ArrayList<GroupsFragment.BoardRow>(), ""));
        save(box, "board-empty-ar");
    }

    /** The Drive block with no account: the button offers sign-in and there is no account line. */
    @Test
    public void driveSignedOut() {
        drive("drive-out-ar", "");
    }

    @Test
    public void driveSignedIn() {
        drive("drive-in-ar", "student@example.com");
    }

    @Test
    @Config(sdk = 34, qualifiers = "en-w390dp-h844dp-xxhdpi")
    public void driveSignedInEnglish() {
        new Prefs(androidx.test.core.app.ApplicationProvider.getApplicationContext())
                .setLanguageTag("en");
        drive("drive-in-en", "student@example.com");
    }

    private void drive(String name, String email) {
        SettingsActivity activity = Robolectric.buildActivity(SettingsActivity.class).setup().get();
        shadowOf(Looper.getMainLooper()).idle();
        android.widget.TextView state = activity.findViewById(R.id.drive_state);
        android.widget.TextView button = activity.findViewById(R.id.drive_signin);
        SettingsActivity.applyDriveState(state, button, email, activity);
        shadowOf(Looper.getMainLooper()).idle();
        android.view.ViewGroup root =
                (android.view.ViewGroup) activity.findViewById(android.R.id.content);
        int w = 1080;
        root.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
        int h = Math.max(1, root.getMeasuredHeight());
        root.layout(0, 0, w, h);
        shadowOf(Looper.getMainLooper()).idle();

        android.widget.TextView title = null;
        for (int i = 0; i < root.getChildCount(); i++) {
            title = findText((android.view.ViewGroup) root.getChildAt(i),
                    activity.getString(R.string.settings_drive_title));
            if (title != null) {
                break;
            }
        }
        android.graphics.Rect band = new android.graphics.Rect();
        if (title == null) {
            band.set(0, 0, w, h);
        } else {
            android.graphics.Rect top = new android.graphics.Rect();
            root.offsetDescendantRectToMyCoords(title, top);
            android.widget.TextView hint = findText(root,
                    activity.getString(R.string.settings_drive_hint));
            android.graphics.Rect bottom = new android.graphics.Rect();
            if (hint != null) {
                root.offsetDescendantRectToMyCoords(hint, bottom);
            } else {
                bottom.set(top.left, top.bottom + 400, top.right, top.bottom + 500);
            }
            int pad = Math.round(12 * activity.getResources().getDisplayMetrics().density);
            band.set(0, Math.max(0, top.top - pad), w, Math.min(h, bottom.bottom + pad));
        }
        Bitmap full = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        root.draw(new Canvas(full));
        Bitmap crop = Bitmap.createBitmap(full, 0, band.top, w, Math.max(1, band.height()));
        try (FileOutputStream stream = new FileOutputStream(new File("/tmp/" + name + ".png"))) {
            crop.compress(Bitmap.CompressFormat.PNG, 100, stream);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
        System.out.println("PROBE " + name + " " + w + "x" + crop.getHeight());
    }

    private android.widget.TextView findText(android.view.ViewGroup parent, String text) {
        for (int i = 0; i < parent.getChildCount(); i++) {
            View child = parent.getChildAt(i);
            if (child instanceof android.widget.TextView
                    && text.contentEquals(((android.widget.TextView) child).getText())) {
                return (android.widget.TextView) child;
            }
            if (child instanceof android.view.ViewGroup) {
                android.widget.TextView found = findText((android.view.ViewGroup) child, text);
                if (found != null) {
                    return found;
                }
            }
        }
        return null;
    }

    @Test
    public void boardsCardOpen() {
        MainActivity activity = Robolectric.buildActivity(MainActivity.class).setup().get();
        shadowOf(Looper.getMainLooper()).idle();
        LinearLayout box = column(activity);
        box.addView(GroupsFragment.cardsRow(activity, GroupsFragment.CARD_BOARDS, 2, w -> { }));
        LinearLayout groups = GroupsFragment.box(activity,
                activity.getString(R.string.groups_board_groups_title));
        java.util.List<GroupsFragment.BoardRow> groupRows = new java.util.ArrayList<>();
        groupRows.add(board("g7", "أبطال الثانوية", 4820, 1));
        groupRows.add(board("g3", "مذاكرة الليل", 3910, 2));
        GroupsFragment.BoardRow mine = board("g1", GROUP_A, 3440, 3);
        mine.mine = true;
        groupRows.add(mine);
        groupRows.add(board("g9", "طلاب هندسة", 2980, 4));
        groups.addView(GroupsFragment.boardRows(activity, groupRows, "g1"));
        box.addView(groups);

        LinearLayout people = GroupsFragment.box(activity,
                activity.getString(R.string.groups_board_people_title));
        java.util.List<GroupsFragment.BoardRow> peopleRows = new java.util.ArrayList<>();
        peopleRows.add(board("u2", "مريم", 320, 1));
        peopleRows.add(board("u5", "يوسف", 280, 2));
        GroupsFragment.BoardRow me = board("u3", "حمزة", 210, 3);
        me.mine = true;
        me.tagRes = R.string.board_you;
        peopleRows.add(me);
        peopleRows.add(board("u8", "User4821", 150, 4));
        people.addView(GroupsFragment.boardRows(activity, peopleRows, "u3"));
        box.addView(people);
        save(box, "groups-boards-ar");
    }

    @Test
    public void invitesCardOpen() {
        MainActivity activity = Robolectric.buildActivity(MainActivity.class).setup().get();
        shadowOf(Looper.getMainLooper()).idle();
        LinearLayout box = column(activity);
        box.addView(GroupsFragment.cardsRow(activity, GroupsFragment.CARD_INVITES, 2, w -> { }));
        LinearLayout sent = GroupsFragment.box(activity,
                activity.getString(R.string.invites_sent_title));
        android.widget.TextView one = new android.widget.TextView(activity);
        one.setText(activity.getString(R.string.invites_sent_row, GROUP_A,
                activity.getString(R.string.invite_status_pending)));
        one.setTextSize(13f);
        one.setPadding(0, 12, 0, 12);
        one.setTextColor(ContextCompat.getColor(activity, R.color.text_primary));
        sent.addView(one);
        android.widget.TextView two = new android.widget.TextView(activity);
        two.setText(activity.getString(R.string.invites_sent_row, GROUP_B,
                activity.getString(R.string.invite_status_accepted)));
        two.setTextSize(13f);
        two.setPadding(0, 12, 0, 12);
        two.setTextColor(ContextCompat.getColor(activity, R.color.text_primary));
        sent.addView(two);
        box.addView(sent);

        LinearLayout got = GroupsFragment.box(activity,
                activity.getString(R.string.invites_got_title));
        android.widget.TextView from = new android.widget.TextView(activity);
        from.setText(activity.getString(R.string.invite_from, "مريم", GROUP_B));
        from.setTextSize(13f);
        from.setTextColor(ContextCompat.getColor(activity, R.color.text_primary));
        got.addView(from);
        android.widget.LinearLayout buttons = new android.widget.LinearLayout(activity);
        buttons.setOrientation(android.widget.LinearLayout.HORIZONTAL);
        buttons.setPadding(0, 12, 0, 0);
        com.studamic.app.ui.AppButton accept = com.studamic.app.ui.Ui.primary(activity,
                R.string.invite_accept, 0);
        com.studamic.app.ui.AppButton decline = com.studamic.app.ui.Ui.secondary(activity,
                R.string.invite_decline, 0);
        android.widget.LinearLayout.LayoutParams declineParams =
                new android.widget.LinearLayout.LayoutParams(
                        android.view.ViewGroup.LayoutParams.WRAP_CONTENT,
                        android.view.ViewGroup.LayoutParams.WRAP_CONTENT);
        declineParams.setMarginStart(24);
        buttons.addView(accept);
        buttons.addView(decline, declineParams);
        got.addView(buttons);
        box.addView(got);
        save(box, "groups-invites-ar");
    }

    @Test
    public void boardsEmpty() {
        MainActivity activity = Robolectric.buildActivity(MainActivity.class).setup().get();
        shadowOf(Looper.getMainLooper()).idle();
        LinearLayout box = column(activity);
        box.addView(GroupsFragment.cardsRow(activity, GroupsFragment.CARD_BOARDS, 0, w -> { }));
        LinearLayout groups = GroupsFragment.box(activity,
                activity.getString(R.string.groups_board_groups_title));
        groups.addView(GroupsFragment.boardRows(activity,
                new java.util.ArrayList<GroupsFragment.BoardRow>(), ""));
        box.addView(groups);
        LinearLayout people = GroupsFragment.box(activity,
                activity.getString(R.string.groups_board_people_title));
        people.addView(GroupsFragment.boardRows(activity,
                new java.util.ArrayList<GroupsFragment.BoardRow>(), ""));
        box.addView(people);
        save(box, "groups-boards-empty-ar");
    }

    @Test
    @Config(sdk = 34, qualifiers = "en-w390dp-h844dp-xxhdpi")
    public void boardsCardOpenEnglish() {
        new Prefs(androidx.test.core.app.ApplicationProvider.getApplicationContext())
                .setLanguageTag("en");
        MainActivity activity = Robolectric.buildActivity(MainActivity.class).setup().get();
        shadowOf(Looper.getMainLooper()).idle();
        LinearLayout box = column(activity);
        box.addView(GroupsFragment.cardsRow(activity, GroupsFragment.CARD_BOARDS, 2, w -> { }));
        LinearLayout groups = GroupsFragment.box(activity,
                activity.getString(R.string.groups_board_groups_title));
        java.util.List<GroupsFragment.BoardRow> groupRows = new java.util.ArrayList<>();
        groupRows.add(board("g7", "High school heroes", 4820, 1));
        groupRows.add(board("g3", "Night study", 3910, 2));
        GroupsFragment.BoardRow mine = board("g1", "Study crew", 3440, 3);
        mine.mine = true;
        groupRows.add(mine);
        groups.addView(GroupsFragment.boardRows(activity, groupRows, "g1"));
        box.addView(groups);
        LinearLayout people = GroupsFragment.box(activity,
                activity.getString(R.string.groups_board_people_title));
        java.util.List<GroupsFragment.BoardRow> peopleRows = new java.util.ArrayList<>();
        peopleRows.add(board("u2", "Mariam", 320, 1));
        peopleRows.add(board("u5", "Youssef", 280, 2));
        GroupsFragment.BoardRow me = board("u3", "Hamza", 210, 3);
        me.mine = true;
        me.tagRes = R.string.board_you;
        peopleRows.add(me);
        people.addView(GroupsFragment.boardRows(activity, peopleRows, "u3"));
        box.addView(people);
        save(box, "groups-boards-en");
    }
}
