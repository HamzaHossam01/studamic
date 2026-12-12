package com.studamic.app.ui;

import com.studamic.app.R;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** The six bottom-bar tabs, what each one looks like, and the order they are shown in. */
public final class TabOrder {

    public static final String[] KEYS = {"home", "timer", "subjects", "planner", "groups", "stats"};

    private TabOrder() {
    }

    public static int idFor(String key) {
        if ("timer".equals(key)) {
            return R.id.nav_timer;
        }
        if ("subjects".equals(key)) {
            return R.id.nav_subjects;
        }
        if ("planner".equals(key)) {
            return R.id.nav_planner;
        }
        if ("groups".equals(key)) {
            return R.id.nav_groups;
        }
        if ("stats".equals(key)) {
            return R.id.nav_stats;
        }
        return R.id.nav_home;
    }

    public static int iconFor(String key) {
        if ("timer".equals(key)) {
            return R.drawable.nav_timer;
        }
        if ("subjects".equals(key)) {
            return R.drawable.nav_subjects;
        }
        if ("planner".equals(key)) {
            return R.drawable.nav_planner;
        }
        if ("groups".equals(key)) {
            return R.drawable.nav_groups;
        }
        if ("stats".equals(key)) {
            return R.drawable.nav_stats;
        }
        return R.drawable.nav_home;
    }

    public static int labelFor(String key) {
        if ("timer".equals(key)) {
            return R.string.tab_timer;
        }
        if ("subjects".equals(key)) {
            return R.string.tab_subjects;
        }
        if ("planner".equals(key)) {
            return R.string.tab_planner;
        }
        if ("groups".equals(key)) {
            return R.string.tab_groups;
        }
        if ("stats".equals(key)) {
            return R.string.tab_stats;
        }
        return R.string.tab_home;
    }

    /** Whatever was saved, always exactly the six tabs, each once, in a usable order. */
    public static List<String> keys(String saved) {
        List<String> out = new ArrayList<>();
        if (saved != null) {
            for (String part : saved.split(",")) {
                String key = part.trim();
                if (isKey(key) && !out.contains(key)) {
                    out.add(key);
                }
            }
        }
        for (String key : KEYS) {
            if (!out.contains(key)) {
                out.add(key);
            }
        }
        return out;
    }

    public static String join(List<String> keys) {
        return android.text.TextUtils.join(",", keys);
    }

    public static String defaultOrder() {
        return android.text.TextUtils.join(",", Arrays.asList(KEYS));
    }

    private static boolean isKey(String key) {
        return Arrays.asList(KEYS).contains(key);
    }
}
