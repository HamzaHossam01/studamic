package com.studamic.app.util;

import android.content.Context;

import com.studamic.app.BuildConfig;
import com.studamic.app.R;
import com.studamic.app.data.Db;
import com.studamic.app.data.Prefs;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Profile frames. Fifty of them, every one earned from something the app already measures:
 * streaks, hours, sessions, subjects, days, goal days, points, clean sessions and flashcards.
 * Nothing here is bought, and no frame is behind anything paid.
 */
public final class Frames {

    public static final String NONE = "none";
    public static final String DEV = "dev_crown";

    /** What a frame asks for. */
    public enum Rule {STREAK, LONGEST, HOURS, SESSIONS, SUBJECTS, DAYS, GOAL_DAYS, POINTS, CLEAN, CARDS}

    public static final class Frame {
        public final String id;
        public final Rule rule;
        public final int target;
        public final int colorRes;
        /** 1 thin ring, 2 thick ring, 3 double ring, 4 dashed, 5 soft glow. */
        public final int style;
        public final boolean exclusive;

        Frame(String id, Rule rule, int target, int colorRes, int style, boolean exclusive) {
            this.id = id;
            this.rule = rule;
            this.target = target;
            this.colorRes = colorRes;
            this.style = style;
            this.exclusive = exclusive;
        }
    }

    private static final int[] STREAK_TARGETS = {3, 7, 14, 30, 60};
    private static final int[] LONGEST_TARGETS = {10, 30, 90, 180, 365};
    private static final int[] HOUR_TARGETS = {5, 25, 50, 100, 250};
    private static final int[] SESSION_TARGETS = {10, 50, 100, 250, 500};
    private static final int[] SUBJECT_TARGETS = {1, 3, 5, 8, 12};
    private static final int[] DAY_TARGETS = {5, 20, 50, 100, 200};
    private static final int[] GOAL_TARGETS = {1, 5, 20, 50, 100};
    private static final int[] POINT_TARGETS = {500, 2000, 5000, 10000, 20000};
    private static final int[] CLEAN_TARGETS = {5, 25, 100, 250, 500};
    private static final int[] CARD_TARGETS = {10, 50, 200, 500, 1000};

    private static List<Frame> all;

    private Frames() {
    }

    /** Every frame in the app, in the order the gallery shows them. */
    public static synchronized List<Frame> all() {
        if (all != null) {
            return all;
        }
        List<Frame> list = new ArrayList<>();
        add(list, "streak", Rule.STREAK, STREAK_TARGETS, R.color.frame_streak);
        add(list, "longest", Rule.LONGEST, LONGEST_TARGETS, R.color.frame_longest);
        add(list, "hours", Rule.HOURS, HOUR_TARGETS, R.color.frame_hours);
        add(list, "sessions", Rule.SESSIONS, SESSION_TARGETS, R.color.frame_sessions);
        add(list, "subjects", Rule.SUBJECTS, SUBJECT_TARGETS, R.color.frame_subjects);
        add(list, "days", Rule.DAYS, DAY_TARGETS, R.color.frame_days);
        add(list, "goal", Rule.GOAL_DAYS, GOAL_TARGETS, R.color.frame_goal);
        add(list, "points", Rule.POINTS, POINT_TARGETS, R.color.frame_points);
        add(list, "clean", Rule.CLEAN, CLEAN_TARGETS, R.color.frame_clean);
        add(list, "cards", Rule.CARDS, CARD_TARGETS, R.color.frame_cards);
        list.add(new Frame(DEV, Rule.STREAK, 0, R.color.dev_gold, 6, true));
        all = list;
        return list;
    }

    private static void add(List<Frame> list, String prefix, Rule rule, int[] targets, int color) {
        for (int i = 0; i < targets.length; i++) {
            list.add(new Frame(prefix + "_" + targets[i], rule, targets[i], color, i + 1, false));
        }
    }

    public static Frame byId(String id) {
        if (id == null) {
            return null;
        }
        for (Frame frame : all()) {
            if (frame.id.equals(id)) {
                return frame;
            }
        }
        return null;
    }

    /** The frames this person may see: the developer frame is not shown to anyone else. */
    public static List<Frame> visible(boolean developer) {
        List<Frame> out = new ArrayList<>();
        for (Frame frame : all()) {
            if (!frame.exclusive || developer) {
                out.add(frame);
            }
        }
        return out;
    }

    /** True when the account signed in is the developer's, taken from the build config. */
    public static boolean isDeveloper() {
        String developer = BuildConfig.DEV_EMAIL == null ? "" : BuildConfig.DEV_EMAIL.trim();
        String email = com.studamic.app.cloud.Cloud.email();
        return !developer.isEmpty() && developer.equalsIgnoreCase(email);
    }

    /** What the person has actually done, read once so fifty frames cost one pass over the data. */
    public static final class Progress {
        public int streak;
        public int longest;
        public long totalMs;
        public int sessions;
        public int subjects;
        public int days;
        public int goalDays;
        public int points;
        public int clean;
        public int cards;

        public int value(Rule rule) {
            switch (rule) {
                case STREAK:
                    return streak;
                case LONGEST:
                    return longest;
                case HOURS:
                    return (int) (totalMs / 3_600_000L);
                case SESSIONS:
                    return sessions;
                case SUBJECTS:
                    return subjects;
                case DAYS:
                    return days;
                case GOAL_DAYS:
                    return goalDays;
                case POINTS:
                    return points;
                case CLEAN:
                    return clean;
                case CARDS:
                    return cards;
                default:
                    return 0;
            }
        }
    }

    public static Progress progress(Context context) {
        Db db = Db.get(context);
        Progress out = new Progress();
        Map<LocalDate, Long> daily = db.dailyTotals();
        long goal = Math.max(1L, new Prefs(context).goalHours()) * 3_600_000L;
        long goalForStreak = Streak.goalMs(db);
        out.streak = Streak.current(db, daily, db.protectedDays());
        out.longest = Streak.longest(db, daily, db.protectedDays());
        for (Map.Entry<LocalDate, Long> entry : daily.entrySet()) {
            long ms = entry.getValue() == null ? 0L : entry.getValue();
            out.totalMs += ms;
            if (ms > 0L) {
                out.days++;
            }
            if (ms >= goal) {
                out.goalDays++;
            }
        }
        out.sessions = db.sessionCount();
        out.subjects = db.subjects().size();
        out.points = db.pointsTotal();
        out.clean = db.cleanSessions();
        int cards = 0;
        for (Db.Subject subject : db.subjects()) {
            cards += db.cards(subject.id).size();
        }
        out.cards = cards;
        if (goalForStreak <= 0L) {
            out.streak = 0;
        }
        return out;
    }

    public static boolean unlocked(Frame frame, Progress progress) {
        if (frame == null) {
            return false;
        }
        if (frame.exclusive) {
            return isDeveloper();
        }
        return progress.value(frame.rule) >= frame.target;
    }

    /** The earning rule, Arabic first and English under it. */
    public static String requirementAr(Context context, Frame frame) {
        return context.getString(ruleRes(frame.rule, false),
                com.studamic.app.ui.Fmt.num(frame.target));
    }

    public static String requirementEn(Context context, Frame frame) {
        return context.getString(ruleRes(frame.rule, true),
                com.studamic.app.ui.Fmt.num(frame.target));
    }

    private static int ruleRes(Rule rule, boolean english) {
        switch (rule) {
            case STREAK:
                return english ? R.string.frame_req_streak_en : R.string.frame_req_streak;
            case LONGEST:
                return english ? R.string.frame_req_longest_en : R.string.frame_req_longest;
            case HOURS:
                return english ? R.string.frame_req_hours_en : R.string.frame_req_hours;
            case SESSIONS:
                return english ? R.string.frame_req_sessions_en : R.string.frame_req_sessions;
            case SUBJECTS:
                return english ? R.string.frame_req_subjects_en : R.string.frame_req_subjects;
            case DAYS:
                return english ? R.string.frame_req_days_en : R.string.frame_req_days;
            case GOAL_DAYS:
                return english ? R.string.frame_req_goal_en : R.string.frame_req_goal;
            case POINTS:
                return english ? R.string.frame_req_points_en : R.string.frame_req_points;
            case CLEAN:
                return english ? R.string.frame_req_clean_en : R.string.frame_req_clean;
            case CARDS:
                return english ? R.string.frame_req_cards_en : R.string.frame_req_cards;
            default:
                return english ? R.string.frame_none : R.string.frame_none;
        }
    }
}
