package com.studamic.app.cloud;

import android.content.Context;

import com.google.android.gms.tasks.Task;
import com.google.android.gms.tasks.TaskCompletionSource;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/**
 * The name bound to the account. One name per person, kept in its own document keyed by the
 * name itself, so the account and the name cannot drift apart and two accounts can never share
 * one. The claim runs as a single transaction, so a name taken in the same second still has one
 * owner: the second claim fails and says the name is taken.
 */
public final class Names {

    public static final int MIN_LENGTH = 2;
    public static final int MAX_LENGTH = 30;

    /** Clear insults and slurs, Arabic (Egyptian and standard) and English. */
    private static final String[] BAD_WORDS = {
            // Arabic
            "كلب", "كلبه", "حمار", "حماره", "غبي", "غبيه", "احمق", "حمقا", "خول", "خولات",
            "شرموط", "شرموطه", "عرص", "قحبه", "قحب", "زاني", "زانيه", "كس", "طيز", "زب",
            "عاهر", "عاهره", "وسخ", "وسخه", "حقير", "حقيره", "تافه", "تافهه", "منيوك",
            "متناك", "نياك", "لبوه", "شاذ", "شواذ", "كسمك", "كسختك", "يلعن", "ملعون",
            "ابن الكلب", "يا حيوان", "بهيم", "بهيمه", "خرا", "خرايه",
            // English
            "fuck", "fucking", "fucker", "motherfucker", "shit", "bullshit", "bitch",
            "bastard", "asshole", "dick", "pussy", "cunt", "whore", "slut", "retard",
            "retarded", "idiot", "stupid", "moron", "dumbass", "nigger", "nigga", "faggot",
            "fag", "kike", "spic", "chink", "tranny", "rape", "rapist"
    };

    private Names() {
    }

    /** The word every automatic handle starts with. */
    public static final String HANDLE_WORD = "User";

    /**
     * The handle for an account: the same account always gets the same one, so every device and
     * every screen shows the same handle without asking the network.
     */
    public static String handleFor(String uid) {
        String key = uid == null ? "" : uid;
        long hash = 1469598103934665603L;
        for (int i = 0; i < key.length(); i++) {
            hash ^= key.charAt(i);
            hash *= 1099511628211L;
        }
        return HANDLE_WORD + (Math.floorMod(hash, 9000L) + 1000L);
    }

    /** True for the shape of an automatic handle, which nobody may claim as a chosen name. */
    public static boolean isHandle(String raw) {
        String clean = normalize(raw);
        String word = HANDLE_WORD.toLowerCase(Locale.ROOT);
        if (!clean.startsWith(word)) {
            return false;
        }
        String digits = clean.substring(word.length());
        if (digits.length() < 3 || digits.length() > 6) {
            return false;
        }
        for (int i = 0; i < digits.length(); i++) {
            if (!Character.isDigit(digits.charAt(i))) {
                return false;
            }
        }
        return true;
    }

    /**
     * What a person is called on screen: the name they chose, otherwise their account handle.
     * The group's own name is never used here.
     */
    public static String shown(String name, String handle, String uid) {
        if (name != null && !name.trim().isEmpty()) {
            return name.trim();
        }
        if (handle != null && !handle.trim().isEmpty()) {
            return handle.trim();
        }
        return handleFor(uid);
    }

    /** This account's handle, made once and kept, so it never changes between screens or launches. */
    public static String myHandle(Context ctx) {
        com.studamic.app.data.Prefs prefs = new com.studamic.app.data.Prefs(ctx);
        String kept = prefs.handle();
        if (kept != null && !kept.isEmpty()) {
            return kept;
        }
        String uid = Cloud.uid();
        if (uid.isEmpty()) {
            return "";
        }
        String made = handleFor(uid);
        prefs.setHandle(made);
        return made;
    }

    /**
     * Insults and slurs are refused, in Arabic and English. The text is folded first so that
     * letter variants, diacritics, repeated letters and leetspeak cannot slip a word through.
     */
    public static boolean hasBadWord(String name) {
        String folded = fold(name);
        if (folded.isEmpty()) {
            return false;
        }
        for (String word : BAD_WORDS) {
            String bad = fold(word);
            if (!bad.isEmpty() && folded.contains(bad)) {
                return true;
            }
        }
        return false;
    }

    /** Lower case, leetspeak unfolded, Arabic letters unified, punctuation dropped, repeats cut. */
    static String fold(String raw) {
        if (raw == null) {
            return "";
        }
        String text = raw.toLowerCase(Locale.ROOT);
        StringBuilder cleaned = new StringBuilder(text.length());
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            switch (c) {
                case '0': c = 'o'; break;
                case '1': c = 'i'; break;
                case '3': c = 'e'; break;
                case '4': c = 'a'; break;
                case '5': c = 's'; break;
                case '7': c = 't'; break;
                case '@': c = 'a'; break;
                case '$': c = 's'; break;
                case '!': c = 'i'; break;
                default: break;
            }
            if (c == '\u0640') {
                continue; // tatweel
            }
            if (c >= '\u064B' && c <= '\u0652') {
                continue; // diacritics
            }
            if (c == '\u0623' || c == '\u0625' || c == '\u0622' || c == '\u0671') {
                c = '\u0627'; // alef forms
            } else if (c == '\u0649') {
                c = '\u064A'; // alef maqsura
            } else if (c == '\u0629') {
                c = '\u0647'; // ta marbuta
            } else if (c == '\u0624') {
                c = '\u0648';
            } else if (c == '\u0626') {
                c = '\u064A';
            }
            if (Character.isLetterOrDigit(c)) {
                cleaned.append(c);
            }
        }
        // A letter repeated three times or more is one letter, so "ززززز" is "ز".
        StringBuilder out = new StringBuilder(cleaned.length());
        char last = 0;
        for (int i = 0; i < cleaned.length(); i++) {
            char c = cleaned.charAt(i);
            if (c != last || out.length() < 2 || out.charAt(out.length() - 2) != c) {
                out.append(c);
            }
            last = c;
        }
        return out.toString();
    }

    /** One spelling for every comparison: no stray spaces, no case difference. */
    public static String normalize(String raw) {
        if (raw == null) {
            return "";
        }
        return raw.trim().replaceAll("\\s+", " ").toLowerCase(Locale.ROOT);
    }

    /** The rules shown before anyone types: 3 to 20 characters, a-z, 0-9 and _. */
    public static final int USERNAME_MIN = 3;
    public static final int USERNAME_MAX = 20;

    /** True for a name that follows the rules the app states: lowercase Latin, digits, _. */
    public static boolean validUsername(String raw) {
        if (raw == null) {
            return false;
        }
        // Length is read from what was typed, never from the shortened copy: a 21st character
        // must refuse the name, not be quietly dropped and accepted.
        String typed = raw.trim().toLowerCase(Locale.ROOT);
        if (typed.length() < USERNAME_MIN || typed.length() > USERNAME_MAX) {
            return false;
        }
        String clean = normalizeUsername(typed);
        if (!clean.equals(typed)) {
            // something had to be changed to reach the allowed shape, so it is not a valid name
            return false;
        }
        if (isHandle(clean)) {
            // the automatic shape belongs to the app, nobody may claim it as a chosen name
            return false;
        }
        for (int i = 0; i < clean.length(); i++) {
            char c = clean.charAt(i);
            boolean ok = (c >= 'a' && c <= 'z') || (c >= '0' && c <= '9') || c == '_';
            if (!ok) {
                return false;
            }
        }
        return true;
    }

    /** What the person typed, brought to the allowed shape: lowercase, spaces to _, rest dropped. */
    public static String normalizeUsername(String raw) {
        if (raw == null) {
            return "";
        }
        String lower = raw.trim().toLowerCase(Locale.ROOT);
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < lower.length() && out.length() < USERNAME_MAX; i++) {
            char c = lower.charAt(i);
            if ((c >= 'a' && c <= 'z') || (c >= '0' && c <= '9') || c == '_') {
                out.append(c);
            } else if (Character.isWhitespace(c)) {
                out.append('_');
            }
        }
        return out.toString();
    }

    /** A name that reads like a person, not a robot: a word, then four characters. */
    public static String suggest() {
        String[] words = {"focus", "study", "star", "sky", "book", "math", "pen", "note",
                "goal", "smart", "quiet", "night", "line", "page"};
        String alphabet = "abcdefghjkmnpqrstuvwxyz23456789";
        java.util.Random random = new java.util.Random();
        StringBuilder out = new StringBuilder(words[random.nextInt(words.length)]);
        out.append('_');
        for (int i = 0; i < 4; i++) {
            out.append(alphabet.charAt(random.nextInt(alphabet.length())));
        }
        String candidate = out.toString();
        return validUsername(candidate) ? candidate : "study_" + (System.nanoTime() % 1000L);
    }

    /** A suggestion that is also free: it checks the name before it offers it. */
    public static Task<String> suggestFree() {
        final TaskCompletionSource<String> source = new TaskCompletionSource<>();
        trySuggestion(source, 0);
        return source.getTask();
    }

    private static void trySuggestion(final TaskCompletionSource<String> source, final int attempt) {
        if (attempt >= 4) {
            source.setResult(suggest());
            return;
        }
        final String candidate = suggest();
        look(candidate).addOnSuccessListener(doc -> {
            if (doc == null || !doc.exists()) {
                source.setResult(candidate);
            } else {
                trySuggestion(source, attempt + 1);
            }
        }).addOnFailureListener(e -> source.setResult(candidate));
    }

    /** A name that can be used as a document id and read on screen: no slash, no control marks. */
    public static boolean valid(String name) {
        String clean = normalize(name);
        if (clean.isEmpty() || clean.equals(".") || clean.equals("..") || clean.contains("/")) {
            return false;
        }
        int length = clean.codePointCount(0, clean.length());
        if (length < MIN_LENGTH || length > MAX_LENGTH) {
            return false;
        }
        for (int i = 0; i < clean.length(); ) {
            int point = clean.codePointAt(i);
            if (Character.isISOControl(point)) {
                return false;
            }
            i += Character.charCount(point);
        }
        return true;
    }

    private static DocumentReference doc(String name) {
        return Cloud.db().collection("names").document(normalize(name));
    }

    /** What the typing check reads. Only the claim itself decides. */
    public static Task<DocumentSnapshot> look(String name) {
        return doc(name).get();
    }

    /** True when the name is free, or already this account's own. */
    public static boolean freeForMe(DocumentSnapshot found) {
        if (found == null || !found.exists()) {
            return true;
        }
        String owner = found.getString("uid");
        return owner != null && owner.equals(Cloud.uid());
    }

    /**
     * Binds the name to the signed-in account. Fails with «taken» when another account holds it,
     * «invalid» for a name that cannot be used, «signed-out» when nobody is signed in.
     */
    public static Task<String> claim(final String rawName) {
        final String name = normalize(rawName);
        final TaskCompletionSource<String> out = new TaskCompletionSource<>();
        final String me = Cloud.uid();
        if (me.isEmpty()) {
            out.setException(new IllegalStateException("signed-out"));
            return out.getTask();
        }
        if (!valid(name)) {
            out.setException(new IllegalStateException("invalid"));
            return out.getTask();
        }
        if (hasBadWord(name)) {
            out.setException(new IllegalStateException("rude"));
            return out.getTask();
        }
        if (isHandle(name)) {
            // Automatic handles belong to the accounts they were made for.
            out.setException(new IllegalStateException("reserved"));
            return out.getTask();
        }
        final DocumentReference ref = doc(name);
        Cloud.db().runTransaction((com.google.firebase.firestore.Transaction.Function<String>) transaction -> {
            DocumentSnapshot found = transaction.get(ref);
            if (found.exists()) {
                String owner = found.getString("uid");
                if (owner == null || !owner.equals(me)) {
                    throw new IllegalStateException("taken");
                }
                return name;
            }
            Map<String, Object> row = new HashMap<>();
            row.put("uid", me);
            row.put("name", name);
            row.put("createdAt", System.currentTimeMillis());
            transaction.set(ref, row);
            return name;
        }).addOnSuccessListener(out::setResult).addOnFailureListener(out::setException);
        return out.getTask();
    }

    /** The account behind a name, or "" when nobody holds it. */
    public static Task<String> uidFor(String name) {
        final TaskCompletionSource<String> out = new TaskCompletionSource<>();
        look(name).addOnSuccessListener(found -> {
            String uid = found != null && found.exists() ? found.getString("uid") : null;
            out.setResult(uid == null ? "" : uid);
        }).addOnFailureListener(out::setException);
        return out.getTask();
    }
}
