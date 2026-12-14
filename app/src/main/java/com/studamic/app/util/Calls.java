package com.studamic.app.util;

import com.studamic.app.R;

/**
 * The achievement for calling other people to study. It counts the invitations that were
 * actually answered, not the ones sent, so nobody can farm it by sending more.
 */
public final class Calls {

    /** Answered invitations needed for each tier. */
    public static final int[] TIERS = {1, 3, 10, 25, 50};

    private Calls() {
    }

    /** 0 = none yet, then one step for every tier reached. */
    public static int tier(int answered) {
        int tier = 0;
        for (int need : TIERS) {
            if (answered >= need) {
                tier++;
            }
        }
        return tier;
    }

    /**
     * The one title the achievement grants, from the first answered invitation onwards. The
     * later steps grow the badge only; the name stays the same. It lives in a single string so
     * changing the wording is one edit.
     */
    public static int titleRes() {
        return R.string.title_caller;
    }

    public static int nextTierAt(int answered) {
        for (int need : TIERS) {
            if (answered < need) {
                return need;
            }
        }
        return TIERS[TIERS.length - 1];
    }
}
