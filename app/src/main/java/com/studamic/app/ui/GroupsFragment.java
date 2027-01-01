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
import com.studamic.app.ui.Tok;
import com.studamic.app.cloud.Cloud;
import com.studamic.app.cloud.Invites;
import com.studamic.app.data.Db;
import com.studamic.app.data.Prefs;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;

/**
 * Study groups as its own tab: sign in with Google, then create a group, join one by code,
 * or see the month's ranking. Nothing else in the app needs an account.
 */
public class GroupsFragment extends Fragment {

    private LinearLayout column;
    /** The area under the three cards, where the open card puts its content. */
    private LinearLayout content;
    private Prefs prefs;
    private String groupId = "";
    /**
     * Which form is open under the list: none, the create form or the join form. One at a time,
     * and it starts closed every time the screen is built.
     */
    private static final int FORM_NONE = 0;
    private static final int FORM_CREATE = 1;
    private static final int FORM_JOIN = 2;
    private int form = FORM_NONE;

    /** Which of the three cards is open under the row. The groups card starts open. */
    public static final int CARD_GROUPS = 1;
    public static final int CARD_BOARDS = 2;
    public static final int CARD_INVITES = 3;
    private int open = CARD_GROUPS;
    /** The live member counts on screen, dropped whenever the screen is built again. */
    private final List<com.google.firebase.firestore.ListenerRegistration> memberWatches
            = new ArrayList<>();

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
                    bindName();
                    build();
                }).addOnFailureListener(e -> toast(getString(R.string.groups_signin_failed)));
            });

    @Override
    public void onHiddenChanged(boolean hidden) {
        super.onHiddenChanged(hidden);
        if (hidden) {
            // leaving the tab closes whatever form was open: it is not a place to come back to
            form = FORM_NONE;
        } else if (column != null) {
            build();
        }
    }

    @Override
    public void onDestroyView() {
        form = FORM_NONE;
        clearMemberWatches();
        super.onDestroyView();
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        LinearLayout root = new LinearLayout(requireContext());
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Tok.color(R.attr.tok_surface));

        // Same header every other tab opens with: the tab's own name in the script face.
        LinearLayout header = new LinearLayout(requireContext());
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(android.view.Gravity.CENTER_VERTICAL);
        header.setPadding(dp(16), dp(14), dp(16), dp(10));

        TextView title = new TextView(requireContext(), null, 0, R.style.Text_Wordmark);
        title.setText(getString(R.string.groups_title));
        LinearLayout.LayoutParams titleParams =
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        header.addView(title, titleParams);

        root.addView(header, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        ScrollView scroll = new ScrollView(requireContext());
        scroll.setBackgroundColor(Tok.color(R.attr.tok_surface));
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
        clearMemberWatches();
        prefs = new Prefs(requireContext());
        column.removeAllViews();
        content = column;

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

        String myName = prefs.profileName();
        if (myName == null || myName.trim().isEmpty()) {
            // This tab is where a username is actually needed, so it is asked here and the tab
            // opens by itself once the name is saved.
            requireProfile(requireContext(), prefs, this::build);
            return;
        }

        java.util.List<String[]> groups = prefs.groups();
        groupId = prefs.cloudGroup();
        if (groupId.isEmpty() && !groups.isEmpty()) {
            groupId = groups.get(0)[0];
            prefs.setCloudGroup(groupId);
        }

        // Three cards across the top, and the open one puts its content underneath, in place.
        column.addView(cardsRow(groups), new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        content = new LinearLayout(requireContext());
        content.setOrientation(LinearLayout.VERTICAL);
        column.addView(content, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        if (open == CARD_GROUPS) {
            buildGroups(groups);
        } else if (open == CARD_BOARDS) {
            showBoards();
        } else if (open == CARD_INVITES) {
            showInvitesBoxes();
        }
    }

    /** The open card's own content: his groups, then the actions and the group he picked. */
    private void buildGroups(java.util.List<String[]> groups) {
        if (!groups.isEmpty()) {
            showGroupsList(groups);
        }
        showGroupActions();
        if (form != FORM_NONE) {
            AppButton cancel = Ui.secondary(requireContext(), R.string.groups_cancel_add, 0);
            cancel.setOnClickListener(v -> {
                form = FORM_NONE;
                build();
            });
            content.addView(cancel, Ui.actionParams(requireContext()));
            // exactly one of the two forms, never both: the person asked for one thing
            if (form == FORM_CREATE) {
                showCreate();
            } else {
                showJoin();
            }
        } else if (!groupId.isEmpty()) {
            showGroup();
        }
    }

    // ------------------------------------------------------------- the three cards

    /** The row itself: groups on the reading side, then the boards, then the invitations. */
    private LinearLayout cardsRow(java.util.List<String[]> groups) {
        return cardsRow(requireContext(), open, groups.size(), which -> {
            open = which;
            build();
        });
    }

    /** The three cards, built apart from the screen so they can be looked at on their own. */
    public static LinearLayout cardsRow(android.content.Context context, final int openCard,
                                        int groupCount, final java.util.function.IntConsumer onPick) {
        LinearLayout row = new LinearLayout(context);
        row.setOrientation(LinearLayout.HORIZONTAL);
        int density = Math.round(context.getResources().getDisplayMetrics().density);
        row.setPadding(0, density * 6, 0, density * 2);

        int gap = density * 8;
        row.addView(card(context, openCard, CARD_GROUPS, context.getString(R.string.groups_card_groups),
                context.getString(R.string.groups_card_groups_sub, Fmt.num(groupCount)),
                onPick, gap, 0));
        row.addView(card(context, openCard, CARD_BOARDS, context.getString(R.string.groups_card_boards),
                context.getString(R.string.groups_card_boards_sub), onPick, gap, gap));
        row.addView(card(context, openCard, CARD_INVITES, context.getString(R.string.groups_card_invites),
                context.getString(R.string.groups_card_invites_sub), onPick, 0, gap));
        return row;
    }

    private static LinearLayout card(android.content.Context context, int openCard, final int which,
                                     String title, String sub,
                                     final java.util.function.IntConsumer onPick,
                                     int startGap, int endGap) {
        int density = Math.round(context.getResources().getDisplayMetrics().density);
        LinearLayout box = new LinearLayout(context);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackgroundResource(openCard == which
                ? R.drawable.bg_card_selected : R.drawable.bg_card);
        int pad = density * 10;
        box.setPadding(pad, pad, pad, pad);
        box.setMinimumHeight(density * 64);

        TextView name = new TextView(context);
        name.setText(title);
        name.setTextSize(13f);
        name.setTypeface(Typeface.DEFAULT_BOLD);
        name.setTextColor(Tok.color(R.attr.tok_ink_primary));
        box.addView(name);

        TextView line = new TextView(context);
        line.setText(sub);
        line.setTextSize(10f);
        line.setTextColor(Tok.color(R.attr.tok_ink_label));
        line.setPadding(0, density * 3, 0, 0);
        box.addView(line);

        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        params.setMarginStart(startGap);
        params.setMarginEnd(endGap);
        box.setLayoutParams(params);
        box.setOnClickListener(v -> onPick.accept(openCard == which ? 0 : which));
        return box;
    }

    // ------------------------------------------------------------- the boards card

    /** The two app-wide boards: groups for the month, people for today. */
    private void showBoards() {
        LinearLayout groupBox = boxWithHeading(R.string.groups_board_groups_title);
        final TextView groupNote = noteInto(groupBox, getString(R.string.groups_board_loading));
        LinearLayout peopleBox = boxWithHeading(R.string.groups_board_people_title);
        final TextView peopleNote = noteInto(peopleBox, getString(R.string.groups_board_loading));

        // The period comes from the server's clock, never from the phone.
        Cloud.serverNow().addOnSuccessListener(now -> {
            if (getContext() == null) {
                return;
            }
            java.util.Calendar calendar = java.util.Calendar.getInstance();
            calendar.setTimeInMillis(now);
            String monthKey = String.format(java.util.Locale.US, "%04d-%02d",
                    calendar.get(java.util.Calendar.YEAR), calendar.get(java.util.Calendar.MONTH) + 1);
            String dayKey = String.format(java.util.Locale.US, "%04d-%02d-%02d",
                    calendar.get(java.util.Calendar.YEAR), calendar.get(java.util.Calendar.MONTH) + 1,
                    calendar.get(java.util.Calendar.DAY_OF_MONTH));
            fillGroupBoard(groupBox, groupNote, monthKey);
            fillPeopleBoard(peopleBox, peopleNote, dayKey);
        }).addOnFailureListener(e -> {
            if (getContext() == null) {
                return;
            }
            groupNote.setText(R.string.groups_board_failed);
            peopleNote.setText(R.string.groups_board_failed);
        });
    }

    private void fillGroupBoard(LinearLayout box, TextView note, String monthKey) {
        Cloud.topGroups(monthKey, 10).addOnSuccessListener(top -> {
            if (getContext() == null) {
                return;
            }
            java.util.List<BoardRow> rows = new java.util.ArrayList<>();
            int place = 1;
            for (DocumentSnapshot doc : top.getDocuments()) {
                BoardRow row = new BoardRow();
                row.gid = doc.getId();
                row.name = doc.getString("name");
                Object minutes = doc.get("monthMinutes");
                row.minutes = minutes instanceof Number ? ((Number) minutes).longValue() : 0L;
                row.place = place++;
                row.mine = row.gid.equals(groupId);
                rows.add(row);
            }
            note.setVisibility(View.GONE);
            box.addView(boardRows(requireContext(), rows, groupId));
            if (groupId == null || groupId.isEmpty()) {
                return;
            }
            for (BoardRow row : rows) {
                if (row.mine) {
                    return;
                }
            }
            // His group is outside the top ten: it still gets its own line with its real place.
            Cloud.boardRow(groupId).addOnSuccessListener(mine -> {
                if (getContext() == null || !mine.exists()
                        || !monthKey.equals(mine.getString("monthKey"))) {
                    return;
                }
                Object minutes = mine.get("monthMinutes");
                final long total = minutes instanceof Number ? ((Number) minutes).longValue() : 0L;
                final String name = mine.getString("name");
                Cloud.groupsAbove(monthKey, total).addOnSuccessListener(above -> {
                    if (getContext() == null) {
                        return;
                    }
                    BoardRow row = new BoardRow();
                    row.gid = groupId;
                    row.name = name;
                    row.minutes = total;
                    row.place = above.size() + 1;
                    row.mine = true;
                    box.addView(noteInto(box, getString(R.string.groups_board_yours)));
                    java.util.List<BoardRow> one = new java.util.ArrayList<>();
                    one.add(row);
                    box.addView(boardRows(requireContext(), one, groupId));
                });
            });
        }).addOnFailureListener(e -> {
            if (getContext() != null) {
                note.setText(failureText(e));
            }
        });
    }

    private void fillPeopleBoard(LinearLayout box, TextView note, String dayKey) {
        Cloud.topPeople(dayKey, 10).addOnSuccessListener(top -> {
            if (getContext() == null) {
                return;
            }
            java.util.List<BoardRow> rows = new java.util.ArrayList<>();
            int place = 1;
            for (DocumentSnapshot doc : top.getDocuments()) {
                BoardRow row = new BoardRow();
                row.gid = doc.getId();
                row.name = doc.getString("name");
                Object minutes = doc.get("dayMinutes");
                row.minutes = minutes instanceof Number ? ((Number) minutes).longValue() : 0L;
                row.place = place++;
                row.mine = row.gid.equals(Cloud.uid());
                row.tagRes = R.string.board_you;
                rows.add(row);
            }
            note.setVisibility(View.GONE);
            box.addView(boardRows(requireContext(), rows, Cloud.uid()));
            for (BoardRow row : rows) {
                if (row.mine) {
                    return;
                }
            }
            Cloud.peopleRow(Cloud.uid()).addOnSuccessListener(mine -> {
                if (getContext() == null || !mine.exists()
                        || !dayKey.equals(mine.getString("dayKey"))) {
                    return;
                }
                Object minutes = mine.get("dayMinutes");
                final long total = minutes instanceof Number ? ((Number) minutes).longValue() : 0L;
                final String name = mine.getString("name");
                Cloud.peopleAbove(dayKey, total).addOnSuccessListener(above -> {
                    if (getContext() == null) {
                        return;
                    }
                    BoardRow row = new BoardRow();
                    row.gid = Cloud.uid();
                    row.name = name;
                    row.minutes = total;
                    row.place = above.size() + 1;
                    row.mine = true;
                    row.tagRes = R.string.board_you;
                    box.addView(noteInto(box, getString(R.string.groups_board_you)));
                    java.util.List<BoardRow> one = new java.util.ArrayList<>();
                    one.add(row);
                    box.addView(boardRows(requireContext(), one, Cloud.uid()));
                });
            });
        }).addOnFailureListener(e -> {
            if (getContext() != null) {
                note.setText(failureText(e));
            }
        });
    }

    // ---------------------------------------------------------- the invitations card

    /** Everything he sent and everything he received, in two boxes. */
    private void showInvitesBoxes() {
        LinearLayout sentBox = boxWithHeading(R.string.invites_sent_title);
        final TextView sentNote = noteInto(sentBox, getString(R.string.invites_loading));
        LinearLayout gotBox = boxWithHeading(R.string.invites_got_title);
        final TextView gotNote = noteInto(gotBox, getString(R.string.invites_loading));

        Invites.sent().addOnSuccessListener(snapshot -> {
            if (getContext() == null) {
                return;
            }
            sentNote.setVisibility(View.GONE);
            java.util.List<DocumentSnapshot> rows = new java.util.ArrayList<>(snapshot.getDocuments());
            java.util.Collections.sort(rows, (a, b) -> {
                Long left = a.getLong("createdAt");
                Long right = b.getLong("createdAt");
                return Long.compare(right == null ? 0L : right, left == null ? 0L : left);
            });
            if (rows.isEmpty()) {
                noteInto(sentBox, getString(R.string.invites_sent_empty));
                return;
            }
            for (DocumentSnapshot invite : rows) {
                sentBox.addView(sentInviteRow(invite));
            }
        }).addOnFailureListener(e -> {
            if (getContext() != null) {
                sentNote.setText(failureText(e));
            }
        });

        Invites.received().addOnSuccessListener(snapshot -> {
            if (getContext() == null) {
                return;
            }
            gotNote.setVisibility(View.GONE);
            java.util.List<DocumentSnapshot> rows = new java.util.ArrayList<>(snapshot.getDocuments());
            java.util.Collections.sort(rows, (a, b) -> {
                Long left = a.getLong("createdAt");
                Long right = b.getLong("createdAt");
                return Long.compare(right == null ? 0L : right, left == null ? 0L : left);
            });
            if (rows.isEmpty()) {
                noteInto(gotBox, getString(R.string.invites_got_empty));
                return;
            }
            for (DocumentSnapshot invite : rows) {
                gotBox.addView("pending".equals(invite.getString("status"))
                        ? inviteRow(invite) : answeredInviteRow(invite));
            }
        }).addOnFailureListener(e -> {
            if (getContext() != null) {
                gotNote.setText(failureText(e));
            }
        });
    }

    /** One invitation waiting for an answer: who sent it, for which group, and two buttons. */
    private View inviteRow(DocumentSnapshot invite) {
        LinearLayout box = new LinearLayout(requireContext());
        box.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        params.topMargin = dp(6);
        box.setLayoutParams(params);

        TextView text = new TextView(requireContext());
        String from = invite.getString("fromName");
        String group = invite.getString("groupName");
        text.setText(getString(R.string.invite_from, from == null ? "" : from,
                group == null || group.isEmpty() ? getString(R.string.groups_untitled) : group));
        text.setTextSize(13f);
        text.setTextColor(Tok.color(R.attr.tok_ink_primary));
        box.addView(text);

        LinearLayout actions = new LinearLayout(requireContext());
        actions.setOrientation(LinearLayout.HORIZONTAL);
        actions.setGravity(android.view.Gravity.START);
        actions.setPadding(0, dp(6), 0, 0);
        AppButton accept = Ui.primary(requireContext(), R.string.invite_accept, 0);
        AppButton decline = Ui.secondary(requireContext(), R.string.invite_decline, 0);
        accept.setOnClickListener(v -> Invites.accept(requireContext(), invite)
                .addOnSuccessListener(x -> build())
                .addOnFailureListener(e -> toast(getString(inviteText(e)))));
        decline.setOnClickListener(v -> Invites.decline(invite)
                .addOnSuccessListener(x -> build())
                .addOnFailureListener(e -> toast(getString(inviteText(e)))));
        LinearLayout.LayoutParams acceptParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        LinearLayout.LayoutParams declineParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        declineParams.setMarginStart(dp(10));
        actions.addView(accept, acceptParams);
        actions.addView(decline, declineParams);
        box.addView(actions);
        return box;
    }

    /** One invitation he sent: the group and where it stands. */
    private View sentInviteRow(DocumentSnapshot invite) {
        TextView view = new TextView(requireContext());
        String group = invite.getString("groupName");
        view.setText(getString(R.string.invites_sent_row,
                group == null || group.isEmpty() ? getString(R.string.groups_untitled) : group,
                statusWord(invite.getString("status"))));
        view.setTextSize(13f);
        view.setTextColor(Tok.color(R.attr.tok_ink_primary));
        view.setPadding(0, dp(6), 0, dp(6));
        return view;
    }

    /** One invitation he already answered: what he did, with no buttons left. */
    private View answeredInviteRow(DocumentSnapshot invite) {
        TextView view = new TextView(requireContext());
        String group = invite.getString("groupName");
        view.setText(getString(R.string.invites_got_row,
                invite.getString("fromName") == null ? "" : invite.getString("fromName"),
                group == null || group.isEmpty() ? getString(R.string.groups_untitled) : group,
                statusWord(invite.getString("status"))));
        view.setTextSize(13f);
        view.setTextColor(Tok.color(R.attr.tok_ink_label));
        view.setPadding(0, dp(6), 0, dp(6));
        return view;
    }

    /**
     * What to tell him when a read fails. A refusal from the server is not the same as no
     * connection, and saying the wrong one sends him chasing the wrong problem.
     */
    private int failureText(Throwable error) {
        if (error instanceof com.google.firebase.firestore.FirebaseFirestoreException) {
            com.google.firebase.firestore.FirebaseFirestoreException failure =
                    (com.google.firebase.firestore.FirebaseFirestoreException) error;
            if (failure.getCode()
                    == com.google.firebase.firestore.FirebaseFirestoreException.Code.PERMISSION_DENIED) {
                return R.string.groups_no_access;
            }
            if (failure.getCode()
                    == com.google.firebase.firestore.FirebaseFirestoreException.Code.FAILED_PRECONDITION) {
                return R.string.groups_needs_index;
            }
        }
        if (!com.studamic.app.cloud.Cloud.signedIn()) {
            return R.string.groups_needs_signin;
        }
        return R.string.groups_offline;
    }

    /**
     * What to tell him when an invitation cannot be answered or sent. The reason comes from the
     * write itself, so a refusal, a lost connection and a group that is full each say their own
     * thing instead of all sounding like a network problem.
     */
    private int inviteText(Throwable error) {
        String why = com.studamic.app.cloud.Invites.reason(error);
        if (error instanceof IllegalStateException && error.getMessage() != null) {
            why = error.getMessage();
        }
        if ("full".equals(why)) {
            return R.string.invite_full;
        }
        if ("gone".equals(why)) {
            return R.string.invite_gone;
        }
        if ("refused".equals(why)) {
            return R.string.invite_refused;
        }
        if ("offline".equals(why)) {
            return R.string.groups_offline;
        }
        if ("signed-out".equals(why)) {
            return R.string.groups_needs_signin;
        }
        return R.string.invite_failed;
    }

    /**
     * What an invitation's failure says, in words he can act on, and the raw reason underneath so
     * a reason nobody mapped is still visible instead of being swallowed by «جرّب تاني».
     */
    static String[] inviteFailureText(android.content.Context context, Throwable error,
                                      String targetName) {
        String why = error == null ? "" : com.studamic.app.cloud.Invites.reason(error);
        if (error instanceof IllegalStateException && error.getMessage() != null) {
            why = error.getMessage();
        }
        int text;
        switch (why) {
            case "muted":
                text = R.string.invite_target_muted;
                break;
            case "already-invited":
            case "daily-limit":
                text = R.string.invite_recently_invited;
                break;
            case "offline":
                text = R.string.invite_offline;
                break;
            case "refused":
                text = R.string.invite_not_allowed;
                break;
            case "no-user":
                text = R.string.invite_no_user;
                break;
            case "self":
                text = R.string.invite_self;
                break;
            case "already-member":
                text = R.string.invite_already_member;
                break;
            case "invalid":
                text = R.string.invite_name_invalid;
                break;
            case "signed-out":
                text = R.string.groups_needs_signin;
                break;
            case "gone":
                text = R.string.invite_gone;
                break;
            case "full":
                text = R.string.invite_full;
                break;
            default:
                text = R.string.invite_failed;
                break;
        }
        String message = text == R.string.invite_target_muted
                ? context.getString(text, targetName == null ? "" : targetName)
                : context.getString(text);
        return new String[]{message, inviteFailureDetail(error, why)};
    }

    /** The real code and text of the failure, for the small line under the message. */
    static String inviteFailureDetail(Throwable error, String why) {
        if (error instanceof com.google.firebase.firestore.FirebaseFirestoreException) {
            com.google.firebase.firestore.FirebaseFirestoreException failure =
                    (com.google.firebase.firestore.FirebaseFirestoreException) error;
            String text = failure.getMessage() == null ? "" : failure.getMessage();
            return failure.getCode().name() + (text.isEmpty() ? "" : " · " + text);
        }
        String text = error == null || error.getMessage() == null ? "" : error.getMessage();
        boolean known = "muted".equals(why) || "already-invited".equals(why)
                || "daily-limit".equals(why) || "offline".equals(why) || "refused".equals(why)
                || "no-user".equals(why) || "self".equals(why) || "already-member".equals(why)
                || "invalid".equals(why) || "signed-out".equals(why) || "gone".equals(why)
                || "full".equals(why);
        if (known && !"refused".equals(why)) {
            return "";
        }
        if (text.isEmpty() && error != null) {
            text = error.getClass().getSimpleName();
        }
        return text;
    }

    private String statusWord(String status) {
        int text = "accepted".equals(status) ? R.string.invite_status_accepted
                : "declined".equals(status) ? R.string.invite_status_declined
                : R.string.invite_status_pending;
        return getString(text);
    }

    /** A box under the cards: its heading, then its content. */
    private LinearLayout boxWithHeading(int titleRes) {
        LinearLayout box = box(requireContext(), getString(titleRes));
        content.addView(box);
        return box;
    }

    /** One box, built apart from the screen so it can be looked at on its own. */
    public static LinearLayout box(android.content.Context context, String title) {
        int density = Math.round(context.getResources().getDisplayMetrics().density);
        LinearLayout box = new LinearLayout(context);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackgroundResource(R.drawable.bg_card);
        int pad = density * 14;
        box.setPadding(pad, pad, pad, pad);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        params.topMargin = density * 10;
        box.setLayoutParams(params);
        headingInto(box, context, title);
        return box;
    }

    private TextView noteInto(LinearLayout box, String text) {
        return note(requireContext(), box, text);
    }

    public static TextView note(android.content.Context context, LinearLayout box, String text) {
        int density = Math.round(context.getResources().getDisplayMetrics().density);
        TextView view = new TextView(context);
        view.setText(text);
        view.setTextSize(13f);
        view.setTextColor(Tok.color(R.attr.tok_ink_label));
        view.setPadding(0, density * 4, 0, density * 4);
        box.addView(view);
        return view;
    }

    /** Every group this person is in, one card each: name, role, members and his hours. */
    private void showGroupsList(java.util.List<String[]> groups) {
        LinearLayout holder = new LinearLayout(requireContext());
        holder.setOrientation(LinearLayout.VERTICAL);
        content.addView(holder);
        headingInto(holder, requireContext(), getString(R.string.groups_your_groups));
        for (String[] group : groups) {
            holder.addView(groupCard(group[0], group[1]));
        }
    }

    /** One group in the list. Tapping it makes it the group the ranking below is about. */
    private View groupCard(final String gid, String fallbackName) {
        final boolean selected = gid.equals(groupId);
        // The gear is there from the first frame for a group he owns, so it never waits on the read.
        final LinearLayout card = groupCardFor(requireContext(),
                fallbackName == null || fallbackName.isEmpty()
                        ? getString(R.string.groups_untitled) : fallbackName,
                getString(R.string.groups_loading), selected, prefs.ownsGroup(gid),
                v -> startActivity(new Intent(requireContext(), GroupSettingsActivity.class)
                        .putExtra(GroupSettingsActivity.EXTRA_GROUP, gid)));
        final LinearLayout head = (LinearLayout) card.findViewWithTag("group_card_header");
        final TextView name = (TextView) head.getChildAt(0);
        final TextView meta = (TextView) card.getChildAt(1);
        card.setOnClickListener(v -> {
            prefs.setCloudGroup(gid);
            form = FORM_NONE;
            build();
        });

        // The line under the name: who he is there, how many people are in it now, his hours.
        final boolean[] owner = {prefs.ownsGroup(gid)};
        final int[] members = {prefs.memberCount(gid)};
        final long[] minutes = {0};
        final boolean[] unread = {false};
        final Runnable paint = () -> {
            if (getContext() == null || unread[0]) {
                return;
            }
            meta.setText(cardMeta(requireContext(), owner[0], members[0], minutes[0]));
        };
        // The members themselves are the count, so a join, a leave or a removal shows here at once.
        watchMemberCount(gid, count -> {
            prefs.setMemberCount(gid, count);
            members[0] = count;
            paint.run();
        });

        Cloud.group(gid).addOnSuccessListener(doc -> {
            if (getContext() == null) {
                return;
            }
            String real = doc.getString("name");
            if (real != null && !real.equals(prefs.nameOf(gid))) {
                prefs.rememberGroup(gid, real);
            }
            if (members[0] < 0 && doc.contains("memberCount")) {
                // The stored number only stands in until the members answer.
                members[0] = ((Number) doc.get("memberCount")).intValue();
            }
            owner[0] = Cloud.uid().equals(doc.getString("ownerUid"));
            prefs.setOwnsGroup(gid, owner[0]);
            if (owner[0]) {
                // Only the owner ever gets the gear: everyone else sees the card as it was.
                addSettingsGear(card, v -> startActivity(new Intent(requireContext(),
                        GroupSettingsActivity.class)
                        .putExtra(GroupSettingsActivity.EXTRA_GROUP, gid)));
            }
            name.setText(real == null || real.isEmpty() ? getString(R.string.groups_untitled) : real);
            Cloud.myMembership(gid).addOnSuccessListener(mine -> {
                minutes[0] = mine != null && mine.contains("monthMinutes")
                        ? ((Number) mine.get("monthMinutes")).longValue() : 0L;
                paint.run();
            }).addOnFailureListener(e -> paint.run());
            paint.run();
        }).addOnFailureListener(e -> {
            if (getContext() != null) {
                unread[0] = true;
                meta.setText(R.string.groups_offline);
            }
        });
        return card;
    }

    /** Watches how many people are in the group, and drops the watch when the screen goes. */
    private void watchMemberCount(String gid, Cloud.CountListener listener) {
        try {
            memberWatches.add(Cloud.watchMemberCount(gid, listener));
        } catch (Throwable ignored) {
            // signed out or no cloud yet: the card keeps the number it already had
        }
    }

    private void clearMemberWatches() {
        for (com.google.firebase.firestore.ListenerRegistration watch : memberWatches) {
            try {
                watch.remove();
            } catch (Throwable ignored) {
                // already gone
            }
        }
        memberWatches.clear();
    }

    /**
     * The line under a group's name: his role there, how many people are in it now, and his hours
     * this month. Never zero people, because he is in it.
     */
    public static String cardMeta(android.content.Context context, boolean owner, int members,
                                  long minutes) {
        return context.getString(R.string.groups_card_meta,
                context.getString(owner ? R.string.groups_owner_badge : R.string.groups_role_member),
                Fmt.num(Math.max(1, members)),
                Fmt.durationWords((int) minutes));
    }

    /**
     * The card itself: the group's name, then its role, how many members it has and his hours in
     * it this month. Shared with the screenshots so what is checked is what ships.
     */
    public static LinearLayout groupCardView(android.content.Context context, CharSequence title,
                                             CharSequence meta, boolean selected) {
        float density = context.getResources().getDisplayMetrics().density;
        LinearLayout card = new LinearLayout(context);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackgroundResource(R.drawable.bg_card);
        int pad = Math.round(14 * density);
        card.setPadding(pad, pad, pad, pad);
        LinearLayout.LayoutParams cardParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        cardParams.topMargin = Math.round(8 * density);
        card.setLayoutParams(cardParams);

        LinearLayout head = new LinearLayout(context);
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.setGravity(android.view.Gravity.CENTER_VERTICAL);
        // tagged so the owner's gear can be added beside the name once the group is read
        head.setTag("group_card_header");
        TextView name = new TextView(context);
        name.setTextSize(15f);
        name.setTypeface(Typeface.DEFAULT_BOLD);
        name.setTextColor(Tok.color(R.attr.tok_ink_primary));
        name.setText(title);
        head.addView(name, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        card.addView(head, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        TextView line = new TextView(context);
        line.setTextSize(12f);
        line.setTextColor(Tok.color(R.attr.tok_ink_label));
        line.setPadding(0, Math.round(4 * density), 0, 0);
        line.setText(meta);
        card.addView(line);

        if (selected) {
            TextView mark = new TextView(context);
            mark.setText(R.string.groups_selected);
            mark.setTextSize(11f);
            mark.setTextColor(Tok.color(R.attr.tok_signal_ink));
            mark.setPadding(0, Math.round(4 * density), 0, 0);
            card.addView(mark);
        }
        return card;
    }

    /**
     * One card of the list as the screen builds it: the shared card, with the owner's gear when the
     * group is his. Shared with the tests so what is checked is what ships.
     */
    public static LinearLayout groupCardFor(android.content.Context context, CharSequence title,
                                            CharSequence meta, boolean selected, boolean owner,
                                            android.view.View.OnClickListener open) {
        LinearLayout card = groupCardView(context, title, meta, selected);
        if (owner && open != null) {
            addSettingsGear(card, open);
        }
        return card;
    }

    /**
     * The owner's gear beside a group's name. It is only ever added for the group's owner, so a
     * member never sees a control they cannot use, and adding it twice leaves one gear.
     */
    public static void addSettingsGear(LinearLayout card, android.view.View.OnClickListener open) {
        android.view.View head = card.findViewWithTag("group_card_header");
        if (!(head instanceof LinearLayout)) {
            return;
        }
        if (((LinearLayout) head).findViewWithTag("group_settings_gear") != null) {
            return;
        }
        android.content.Context context = card.getContext();
        ImageView gear = new ImageView(context);
        gear.setImageResource(R.drawable.ic_settings_gear);
        gear.setColorFilter(Tok.color(R.attr.tok_ink_label));
        gear.setContentDescription(context.getString(R.string.groups_settings_open));
        gear.setTag("group_settings_gear");
        gear.setBackgroundResource(selectableBackground(context));
        int side = Ui.dp(context, 32);
        gear.setPadding(Ui.dp(context, 7), Ui.dp(context, 7), Ui.dp(context, 7), Ui.dp(context, 7));
        gear.setOnClickListener(open);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(side, side);
        params.setMarginStart(Ui.dp(context, 8));
        ((LinearLayout) head).addView(gear, params);
    }

    private static int selectableBackground(android.content.Context context) {
        android.util.TypedValue value = new android.util.TypedValue();
        context.getTheme().resolveAttribute(android.R.attr.selectableItemBackgroundBorderless,
                value, true);
        return value.resourceId;
    }

    /** «مجموعة جديدة» و«انضم بكود» جنب بعض، تحت قائمة المجموعات. */
    private void showGroupActions() {
        content.addView(groupsActionsRow(requireContext(), () -> {
            form = FORM_CREATE;
            build();
        }, () -> {
            form = FORM_JOIN;
            build();
        }), new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
    }

    /** The two actions under the list, side by side and the same width. Shared with the screenshots. */
    public static LinearLayout groupsActionsRow(android.content.Context context,
                                                final Runnable onAdd, final Runnable onJoin) {
        LinearLayout row = new LinearLayout(context);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(android.view.Gravity.CENTER);
        int gap = Ui.dp(context, 10);
        row.setPadding(0, Ui.dp(context, 14), 0, 0);
        AppButton add = Ui.secondary(context, R.string.groups_add, R.drawable.ic_plus);
        AppButton join = Ui.secondary(context, R.string.groups_join, R.drawable.ic_key);
        add.setOnClickListener(v -> onAdd.run());
        join.setOnClickListener(v -> onJoin.run());
        LinearLayout.LayoutParams addParams = new LinearLayout.LayoutParams(
                0, Ui.dp(context, 48), 1f);
        addParams.setMarginEnd(gap);
        row.addView(add, addParams);
        row.addView(join, new LinearLayout.LayoutParams(0, Ui.dp(context, 48), 1f));
        return row;
    }

    /** The groups this person is in, as chips: tap one to switch, tap the last one to add. */
    private View switcher(java.util.List<String[]> groups) {
        return switcherView(requireContext(), prefs, groupId, picked -> {
            form = FORM_NONE;
            prefs.setCloudGroup(picked);
            build();
        }, () -> {
            form = FORM_CREATE;
            build();
        });
    }

    /** Built outside the fragment too, so the switcher can be looked at on its own. */
    public static View switcherView(android.content.Context context, Prefs prefs, String selectedId,
                                    java.util.function.Consumer<String> onPick, Runnable onAdd) {
        android.widget.HorizontalScrollView scroll =
                new android.widget.HorizontalScrollView(context);
        scroll.setHorizontalScrollBarEnabled(false);
        LinearLayout row = new LinearLayout(context);
        row.setOrientation(LinearLayout.HORIZONTAL);
        int pad = Ui.dp(context, 16);
        row.setPadding(pad, Ui.dp(context, 6), pad, Ui.dp(context, 2));
        for (String[] group : prefs.groups()) {
            boolean on = group[0].equals(selectedId);
            String label = group[1] == null || group[1].isEmpty()
                    ? context.getString(R.string.groups_untitled) : group[1];
            TextView chip = chipView(context, label, on);
            chip.setOnClickListener(v -> onPick.accept(group[0]));
            row.addView(chip);
        }
        TextView add = chipView(context, context.getString(R.string.groups_add), false);
        add.setOnClickListener(v -> onAdd.run());
        row.addView(add);
        scroll.addView(row);
        return scroll;
    }

    private static TextView chipView(android.content.Context context, String label, boolean selected) {
        TextView chip = new TextView(context);
        chip.setText(label);
        chip.setTextSize(13f);
        chip.setTextColor(Tok.color(context,
                selected ? R.attr.tok_signal_on_dark : R.attr.tok_ink_primary));
        chip.setBackgroundResource(selected ? R.drawable.bg_chip_on : R.drawable.bg_chip);
        int hp = Ui.dp(context, 14);
        int vp = Ui.dp(context, 8);
        chip.setPadding(hp, vp, hp, vp);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMarginEnd(Ui.dp(context, 8));
        chip.setLayoutParams(lp);
        return chip;
    }


    private void showCreate() {
        content.addView(createForm(requireContext(), prefs, this::build));
    }

    private void showJoin() {
        content.addView(joinForm(requireContext(), prefs, this::build));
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
        goalWords.setTextColor(Tok.color(R.attr.tok_signal_ink));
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
        isPublic.setTextColor(Tok.color(R.attr.tok_ink_primary));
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
                        // Whoever creates a group owns it, so its gear is there from the next frame.
                        prefs.setOwnsGroup(ref.getId(), true);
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
    static void pickDuration(android.content.Context context, int current,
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

    /**
     * Signed in but no name yet: the username is asked here, where it is needed, and whatever the
     * person was doing carries on by itself once it is saved. Nobody is sent to the settings.
     */
    static void requireProfile(final android.content.Context context, final Prefs prefs,
                               final Runnable then) {
        String name = prefs.profileName();
        if (name != null && !name.trim().isEmpty()) {
            then.run();
            return;
        }
        if (!(context instanceof android.app.Activity)) {
            return;
        }
        ProfileSheet.show((android.app.Activity) context, true, then);
    }

    public static void headingInto(LinearLayout parent, android.content.Context context,
                                    String text) {
        TextView view = new TextView(context);
        view.setText(text);
        view.setTextSize(18f);
        view.setTypeface(Typeface.DEFAULT_BOLD);
        view.setTextColor(Tok.color(R.attr.tok_ink_primary));
        view.setPadding(0, Ui.dp(context, 12), 0, Ui.dp(context, 6));
        parent.addView(view);
    }

    /** A field with a real label above it and the example kept as the hint inside. */
    public static EditText fieldInto(LinearLayout parent, android.content.Context context,
                              String label, String hint) {
        TextView caption = new TextView(context);
        caption.setText(label);
        caption.setTextSize(13f);
        caption.setTextColor(Tok.color(R.attr.tok_ink_label));
        caption.setPadding(Ui.dp(context, 4), Ui.dp(context, 12), Ui.dp(context, 4),
                Ui.dp(context, 4));
        parent.addView(caption);

        EditText edit = new EditText(context);
        edit.setBackgroundResource(R.drawable.bg_input);
        edit.setPadding(Ui.dp(context, 14), Ui.dp(context, 12), Ui.dp(context, 14),
                Ui.dp(context, 12));
        edit.setTextColor(Tok.color(R.attr.tok_ink_primary));
        edit.setHintTextColor(Tok.color(R.attr.tok_ink_label));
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
            heading(getString(R.string.groups_title));
            String name = doc.getString("name");
            if (name != null && !name.equals(prefs.nameOf(groupId))) {
                // first time this group is opened: keep its name for the switcher
                prefs.rememberGroup(groupId, name);
                build();
                return;
            }
            String code = doc.getString("inviteCode");
            body(name == null ? groupId : name);
            if (code != null) {
                body(getString(R.string.groups_code_is, code));
            }
            AppButton invite = Ui.primary(requireContext(), R.string.invite_open, R.drawable.ic_plus);
            invite.setOnClickListener(v -> askInvite(name == null ? "" : name));
            content.addView(invite, Ui.actionParams(requireContext()));
            final boolean owner = Cloud.uid().equals(doc.getString("ownerUid"));
            AppButton leave = Ui.secondary(requireContext(), R.string.groups_leave, 0);
            leave.setOnClickListener(v -> {
                if (owner) {
                    new androidx.appcompat.app.AlertDialog.Builder(requireContext())
                            .setTitle(R.string.groups_leave_owner_title)
                            .setMessage(R.string.groups_leave_owner_body)
                            .setPositiveButton(R.string.groups_leave_owner_ok, (d, w) -> leaveNow())
                            .setNegativeButton(R.string.cancel, null)
                            .show();
                    return;
                }
                leaveNow();
            });
            content.addView(leave, Ui.actionParams(requireContext()));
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
            content.addView(back, Ui.actionParams(requireContext()));
        });
    }

    private void showRanking(DocumentSnapshot group) {
        int goal = group.contains("weeklyGoalMinutes")
                ? ((Number) group.get("weeklyGoalMinutes")).intValue() : 600;
        heading(getString(R.string.groups_ranking));
        final LinearLayout rows = new LinearLayout(requireContext());
        rows.setOrientation(LinearLayout.VERTICAL);
        content.addView(rows);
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
                LinearLayout line = rankRow(requireContext(), row, place, isDeveloper(row));
                // Tapping a member opens their profile, which is where the invite lives.
                line.setBackgroundResource(android.R.drawable.list_selector_background);
                line.setOnClickListener(v -> openMember(row));
                rows.addView(line);
                place++;
            }
        }).addOnFailureListener(e -> body(getString(R.string.groups_offline)));
    }

    /** One member's profile: the invite, and the owner's two actions when it is his group. */
    private void openMember(final Cloud.RankRow row) {
        if (getActivity() == null) {
            return;
        }
        final com.studamic.app.ui.MemberSheet.Member member =
                com.studamic.app.ui.MemberSheet.fromRow(row);
        final String gidNow = groupId;
        com.studamic.app.ui.MemberSheet.OwnerActions owner = null;
        if (prefs.ownsGroup(gidNow) && !member.self && row.uid != null) {
            owner = new com.studamic.app.ui.MemberSheet.OwnerActions() {
                @Override
                public void remove() {
                    Cloud.removeMember(gidNow, row.uid)
                            .addOnSuccessListener(x -> {
                                toast(getString(R.string.groups_settings_removed));
                                build();
                            })
                            .addOnFailureListener(e ->
                                    toast(getString(R.string.groups_settings_remove_failed)));
                }

                @Override
                public void transfer() {
                    Cloud.transferOwnership(gidNow, row.uid, member.name)
                            .addOnSuccessListener(x -> {
                                prefs.setOwnsGroup(gidNow, false);
                                toast(getString(R.string.groups_settings_transferred));
                                build();
                            })
                            .addOnFailureListener(e ->
                                    toast(getString(R.string.groups_settings_transfer_failed)));
                }
            };
        }
        com.studamic.app.ui.MemberSheet.show(getActivity(), member, v ->
                com.studamic.app.cloud.Nudges.send(requireContext(), row.uid, member.name)
                        .addOnSuccessListener(done -> toast(getString(R.string.call_sent)))
                        .addOnFailureListener(e -> {
                            String reason = e.getMessage() == null ? "" : e.getMessage();
                            toast("muted".equals(reason) ? getString(R.string.call_muted)
                                    : "daily-limit".equals(reason) ? getString(R.string.call_limit)
                                    : "self".equals(reason) ? getString(R.string.call_muted)
                                    : getString(R.string.call_failed));
                        }), owner);
    }

    /** The name the person already had gets pinned to the account the moment they sign in. */
    private void bindName() {
        if (prefs == null || !prefs.boundName().isEmpty()) {
            return;
        }
        String name = prefs.profileName();
        if (name == null || name.trim().isEmpty()) {
            return;
        }
        com.studamic.app.cloud.Names.claim(name)
                .addOnSuccessListener(bound -> prefs.setBoundName(bound));
    }

    /** Invitations waiting for this account: accepting is the only thing that adds a member. */
    private void askInvite(final String groupName) {
        String mine = prefs.profileName();
        if (mine == null || mine.trim().isEmpty() || prefs.boundName().isEmpty()) {
            Toast.makeText(requireContext(), R.string.invite_need_name, Toast.LENGTH_LONG).show();
            ProfileSheet.show(requireActivity());
            return;
        }
        inviteDialog(requireContext(), groupId, groupName, this::build).show();
    }

    /** The invitation dialog, built apart from the screen so it can be looked at on its own. */
    public static androidx.appcompat.app.AlertDialog inviteDialog(
            final android.content.Context context, final String groupId,
            final String groupName, final Runnable onSent) {
        LinearLayout box = new LinearLayout(context);
        box.setOrientation(LinearLayout.VERTICAL);
        int pad = Ui.dp(context, 20);
        box.setPadding(pad, pad, pad, Ui.dp(context, 14));
        EditText input = fieldInto(box, context, context.getString(R.string.invite_name_label),
                context.getString(R.string.invite_name_hint));
        input.setInputType(InputType.TYPE_CLASS_TEXT
                | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        final TextView status = new TextView(context);
        status.setTextSize(13f);
        status.setPadding(Ui.dp(context, 4), Ui.dp(context, 8), Ui.dp(context, 4), 0);
        status.setTextColor(Tok.color(R.attr.tok_ink_label));
        box.addView(status);

        LinearLayout actions = new LinearLayout(context);
        actions.setOrientation(LinearLayout.HORIZONTAL);
        actions.setGravity(android.view.Gravity.START);
        actions.setPadding(0, Ui.dp(context, 16), 0, 0);
        final AppButton send = Ui.primary(context, R.string.invite_send, 0);
        AppButton cancel = Ui.secondary(context, R.string.cancel, 0);
        LinearLayout.LayoutParams sendParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        LinearLayout.LayoutParams cancelParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        cancelParams.setMarginStart(Ui.dp(context, 10));
        actions.addView(send, sendParams);
        actions.addView(cancel, cancelParams);
        box.addView(actions);

        final TextView detail = new TextView(context);
        detail.setTextSize(11f);
        detail.setTextColor(Tok.color(R.attr.tok_ink_label));
        detail.setPadding(0, Ui.dp(context, 4), 0, 0);
        detail.setVisibility(View.GONE);
        box.addView(detail);

        final androidx.appcompat.app.AlertDialog dialog =
                new androidx.appcompat.app.AlertDialog.Builder(context)
                        .setTitle(R.string.invite_open).setView(box).create();
        send.setOnClickListener(v -> {
            final String typed = com.studamic.app.cloud.Names.normalize(
                    input.getText().toString());
            if (!com.studamic.app.cloud.Names.valid(typed)) {
                status.setText(R.string.invite_name_invalid);
                return;
            }
            send.setEnabled(false);
            Invites.send(context, groupId, groupName, typed)
                    .addOnSuccessListener(x -> {
                        Toast.makeText(context, R.string.invite_sent, Toast.LENGTH_SHORT).show();
                        dialog.dismiss();
                    })
                    .addOnFailureListener(e -> {
                        send.setEnabled(true);
                        String[] said = inviteFailureText(context, e, typed);
                        status.setText(said[0]);
                        detail.setText(said[1]);
                        detail.setVisibility(said[1].isEmpty() ? View.GONE : View.VISIBLE);
                    });
        });
        cancel.setOnClickListener(v -> dialog.dismiss());
        return dialog;
    }


    // ------------------------------------------------------- the app-wide board

    /** One line of the app-wide ranking: place, group name and the group's hours this month. */
    public static class BoardRow {
        public String gid;
        public String name;
        public long minutes;
        public int place;
        public boolean mine;
        /** What the tag on his own row says: a group word on the group board, «أنت» on people. */
        public int tagRes;
    }

    /** The ranking lines, built apart from the screen so they can be looked at on their own. */
    public static LinearLayout boardRows(android.content.Context context,
                                         java.util.List<BoardRow> rows, String myGroupId) {
        LinearLayout list = new LinearLayout(context);
        list.setOrientation(LinearLayout.VERTICAL);
        if (rows.isEmpty()) {
            TextView empty = new TextView(context);
            empty.setText(R.string.groups_board_empty);
            empty.setTextSize(13f);
            empty.setTextColor(Tok.color(R.attr.tok_ink_label));
            list.addView(empty);
            return list;
        }
        for (BoardRow row : rows) {
            list.addView(boardRowView(context, row));
        }
        return list;
    }

    private static LinearLayout boardRowView(android.content.Context context, BoardRow row) {
        LinearLayout line = new LinearLayout(context);
        line.setOrientation(LinearLayout.HORIZONTAL);
        line.setGravity(android.view.Gravity.CENTER_VERTICAL);
        line.setPadding(0, Ui.dp(context, 7), 0, Ui.dp(context, 7));

        TextView text = new TextView(context);
        String name = row.name == null || row.name.trim().isEmpty()
                ? context.getString(R.string.groups_untitled) : row.name;
        String label = context.getString(R.string.groups_board_row,
                Fmt.num(row.place), name, Fmt.durationWords((int) row.minutes));
        text.setText(label);
        text.setTextSize(14f);
        text.setTextColor(Tok.color(context,
                row.mine ? R.attr.tok_signal_ink : R.attr.tok_ink_primary));
        line.addView(text, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        if (row.mine) {
            TextView tag = new TextView(context);
            tag.setText(row.tagRes != 0 ? row.tagRes : R.string.groups_board_mine);
            tag.setTextSize(11f);
            tag.setTextColor(Tok.color(R.attr.tok_signal_ink));
            LinearLayout.LayoutParams tagParams = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            tagParams.setMarginStart(Ui.dp(context, 8));
            line.addView(tag, tagParams);
        }
        return line;
    }

    /** Leaving one group never touches the others: only this id is forgotten. */
    private void leaveNow() {
        Cloud.leaveGroup(groupId);
        prefs.forgetGroup(groupId);
        groupId = prefs.cloudGroup();
        form = FORM_NONE;
        build();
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
        view.setTextColor(Tok.color(R.attr.tok_ink_primary));
        view.setPadding(0, dp(12), 0, dp(6));
        content.addView(view);
    }

    private TextView body(String text) {
        TextView view = new TextView(requireContext());
        view.setText(text);
        view.setTextSize(14f);
        view.setLineSpacing(dp(4), 1f);
        view.setTextColor(Tok.color(R.attr.tok_ink_label));
        view.setPadding(0, dp(4), 0, dp(4));
        content.addView(view);
        return view;
    }

    /** A hairline button with the Google mark on the reading-start side, like every other control. */
    private Button googleButton(String label) {
        com.google.android.material.button.MaterialButton button =
                new com.google.android.material.button.MaterialButton(requireContext(), null,
                        R.style.Button_Studamic_Secondary);
        button.setText(label);
        button.setAllCaps(false);
        button.setGravity(android.view.Gravity.CENTER);
        button.setInsetTop(0);
        button.setInsetBottom(0);
        // Material paints its own filled background unless it is told not to.
        button.setBackground(androidx.core.content.ContextCompat
                .getDrawable(requireContext(), R.drawable.bg_button_secondary));
        button.setBackgroundTintList(null);
        button.setTextColor(Tok.color(R.attr.tok_ink_primary));
        // the mark sits at the reading start, so it swaps sides with the language
        button.setCompoundDrawablesRelativeWithIntrinsicBounds(R.drawable.ic_google, 0, 0, 0);
        button.setCompoundDrawablePadding(dp(10));
        button.setPadding(dp(26), 0, dp(26), 0);
        button.setMinimumWidth(0);
        button.setMinWidth(0);
        return button;
    }

    /** True for the developer account, taken from the build config, never from the display name. */
    private boolean isDeveloper(Cloud.RankRow row) {
        if (row.email != null && Cloud.isDeveloperEmail(row.email)) {
            return true;
        }
        // Older member records carry no email: the signed-in developer still gets the badge.
        return (row.email == null || row.email.isEmpty())
                && Cloud.isDeveloperEmail(Cloud.email())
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
        String handle = row.handle == null || row.handle.trim().isEmpty()
                ? com.studamic.app.cloud.Names.handleFor(row.uid) : row.handle;
        String name = com.studamic.app.cloud.Names.shown(row.name, handle, row.uid);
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
                                Tok.color(R.attr.tok_dev_gold)),
                        start, start + name.length(),
                        android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            }
        }
        text.setText(styled);
        text.setTextColor(Tok.color(R.attr.tok_ink_primary));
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
        word.setTextColor(Tok.color(R.attr.tok_signal_ink));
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
        word.setTextColor(Tok.color(R.attr.tok_dev_gold));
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
        caption.setTextColor(Tok.color(R.attr.tok_ink_label));
        caption.setPadding(dp(4), dp(12), dp(4), dp(4));
        content.addView(caption);

        EditText edit = new EditText(requireContext());
        edit.setBackgroundResource(R.drawable.bg_input);
        edit.setPadding(dp(14), dp(12), dp(14), dp(12));
        edit.setHint(hint);
        edit.setTextColor(Tok.color(R.attr.tok_ink_primary));
        edit.setHintTextColor(Tok.color(R.attr.tok_ink_label));
        edit.setSingleLine(true);
        content.addView(edit);
        return edit;
    }

    private void toast(String text) {
        if (getContext() != null) {
            Toast.makeText(requireContext(), text, Toast.LENGTH_SHORT).show();
        }
    }
}
