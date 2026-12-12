package com.studamic.app.ui;

import android.content.Context;

import com.studamic.app.R;

import java.text.DateFormatSymbols;
import java.text.NumberFormat;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/** Every number, date and duration the UI shows goes through here, in the app locale. */
public final class Fmt {

    private static Context sCtx;
    private static Locale sLocale = Locale.getDefault();
    private static String sTag = "";

    private Fmt() {
    }

    public static void init(Context context) {
        sCtx = context.getApplicationContext();
        sTag = "";
        locale();
    }

    /** Numbers stay Western in every language; dates keep the locale's own digits. */
    private static Locale numLocale() {
        Locale base = locale();
        if (base.getLanguage().equals("ar")) {
            return Locale.forLanguageTag(base.toLanguageTag() + "-u-nu-latn");
        }
        return base;
    }

    /** Follows the language the user picked, not the device language. */
    public static Locale locale() {
        String tag = com.studamic.app.util.AppLocale.languageTag(sCtx);
        if (!tag.equals(sTag)) {
            sTag = tag;
            sLocale = Locale.forLanguageTag(tag);
        }
        return sLocale;
    }

    private static String s(int res) {
        return com.studamic.app.util.AppLocale.safeText(res);
    }

    public static String num(long value) {
        return NumberFormat.getIntegerInstance(numLocale()).format(value);
    }

    public static String num(int value) {
        return num((long) value);
    }

    public static String hours(long ms) {
        NumberFormat nf = NumberFormat.getNumberInstance(numLocale());
        nf.setMinimumFractionDigits(1);
        nf.setMaximumFractionDigits(1);
        return nf.format(ms / 3600000.0);
    }

    public static String duration(long ms) {
        long totalMinutes = ms / 60000L;
        if (ms > 0 && totalMinutes == 0) {
            return s(R.string.less_than_minute);
        }
        long h = totalMinutes / 60L;
        long m = totalMinutes % 60L;
        if (h > 0) {
            return com.studamic.app.util.AppLocale.safeText(R.string.duration_hm, num(h), twoDigits(m));
        }
        return com.studamic.app.util.AppLocale.safeText(R.string.duration_m, num(m));
    }

    /** "0m" reads better with the unit half the size of the figure. */
    public static CharSequence withUnit(String text) {
        android.text.SpannableString sp = new android.text.SpannableString(text);
        int end = text.length();
        int start = end;
        while (start > 0) {
            char c = text.charAt(start - 1);
            if (Character.isDigit(c) || c == ' ') {
                break;
            }
            start--;
        }
        // Only a real unit shrinks: in "أقل من دقيقة" the last word is part of the sentence,
        // not a unit, and shrinking it made one word look big and the next one small.
        if (start < end && start > 0 && end - start <= 3) {
            sp.setSpan(new android.text.style.RelativeSizeSpan(0.58f), start, end,
                    android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
        return sp;
    }

    /** Minutes inside an hour read as 05, not 5. */
    private static String twoDigits(long value) {
        NumberFormat nf = NumberFormat.getIntegerInstance(numLocale());
        nf.setMinimumIntegerDigits(2);
        nf.setGroupingUsed(false);
        return nf.format(value);
    }

    /** A number written the way the app's language writes it: Arabic-Indic in Arabic. */
    public static String localNum(long value) {
        return NumberFormat.getIntegerInstance(locale()).format(value);
    }

    private static String localTwoDigits(int value) {
        NumberFormat nf = NumberFormat.getIntegerInstance(locale());
        nf.setMinimumIntegerDigits(2);
        nf.setGroupingUsed(false);
        return nf.format(value);
    }

    /** Turns Arabic-Indic digits into plain ones, so a typed ١:٣٠ reads as 1:30. */
    public static String plainDigits(String raw) {
        if (raw == null) {
            return "";
        }
        StringBuilder out = new StringBuilder(raw.length());
        for (int i = 0; i < raw.length(); i++) {
            char c = raw.charAt(i);
            if (c >= '\u0660' && c <= '\u0669') {
                out.append((char) ('0' + (c - '\u0660')));
            } else if (c >= '\u06F0' && c <= '\u06F9') {
                out.append((char) ('0' + (c - '\u06F0')));
            } else if (c == '\u066B' || c == '\u066C') {
                out.append(c == '\u066B' ? ':' : ',');
            } else {
                out.append(c);
            }
        }
        return out.toString();
    }

    /** A length of time said out loud: «ساعة و نصف», «ساعتين و 15 دقيقة», «45 دقيقة». */
    public static String durationWords(int minutes) {
        if (minutes <= 0) {
            return s(R.string.dw_none);
        }
        int h = minutes / 60;
        int m = minutes % 60;
        String hours = h == 0 ? "" : hoursWords(h);
        String mins = m == 0 ? "" : (m == 30 ? s(R.string.dw_half) : minutesWords(m));
        if (hours.isEmpty()) {
            return mins;
        }
        if (mins.isEmpty()) {
            return hours;
        }
        return com.studamic.app.util.AppLocale.safeText(R.string.dw_and, hours, mins);
    }

    private static String hoursWords(int h) {
        if (h == 1) {
            return s(R.string.dw_hour_one);
        }
        if (h == 2) {
            return s(R.string.dw_hour_two);
        }
        if (h >= 3 && h <= 10) {
            return com.studamic.app.util.AppLocale.safeText(R.string.dw_hours, localNum(h));
        }
        return com.studamic.app.util.AppLocale.safeText(R.string.dw_hour_many, localNum(h));
    }

    private static String minutesWords(int m) {
        if (m == 1) {
            return s(R.string.dw_min_one);
        }
        if (m == 2) {
            return s(R.string.dw_min_two);
        }
        if (m >= 3 && m <= 10) {
            return com.studamic.app.util.AppLocale.safeText(R.string.dw_mins, localNum(m));
        }
        return com.studamic.app.util.AppLocale.safeText(R.string.dw_min_many, localNum(m));
    }

    /** 90 -> "1:30", for a field that takes hours and minutes. */
    public static String hourMinute(int minutes) {
        return localNum(minutes / 60) + ":" + localTwoDigits(minutes % 60);
    }

    public static String clock(long ms) {
        long total = ms / 1000L;
        long h = total / 3600L;
        long m = (total % 3600L) / 60L;
        long sec = total % 60L;
        NumberFormat nf = NumberFormat.getIntegerInstance(numLocale());
        nf.setMinimumIntegerDigits(2);
        nf.setGroupingUsed(false);
        if (h > 0) {
            return nf.format(h) + ":" + nf.format(m) + ":" + nf.format(sec);
        }
        return nf.format(m) + ":" + nf.format(sec);
    }

    public static String dayName(LocalDate d) {
        return DateTimeFormatter.ofPattern("EEEE", locale()).format(d);
    }

    public static String dayLong(LocalDate d) {
        return DateTimeFormatter.ofPattern("EEEE d MMMM", locale()).format(d);
    }

    public static String dateShort(LocalDate d) {
        return DateTimeFormatter.ofPattern("d MMM yyyy", locale()).format(d);
    }

    public static String monthLabel(YearMonth ym) {
        return DateTimeFormatter.ofPattern("MMMM yyyy", locale()).format(ym);
    }

    public static String time(long epochMs) {
        return DateTimeFormatter.ofPattern("HH:mm", locale())
                .format(java.time.Instant.ofEpochMilli(epochMs).atZone(ZoneId.systemDefault()));
    }

    public static String timeAt(int hour, int minute) {
        NumberFormat nf = NumberFormat.getIntegerInstance(numLocale());
        nf.setMinimumIntegerDigits(2);
        nf.setGroupingUsed(false);
        return nf.format(hour) + ":" + nf.format(minute);
    }

    public static String hourRange(int hour) {
        NumberFormat nf = NumberFormat.getIntegerInstance(numLocale());
        nf.setMinimumIntegerDigits(2);
        nf.setGroupingUsed(false);
        int next = (hour + 1) % 24;
        return com.studamic.app.util.AppLocale.safeText(R.string.stats_best_hour_value, nf.format(hour), nf.format(next));
    }

    /** Saturday-first column index, matching the heatmap grid. */
    public static int weekdayColumn(LocalDate d) {
        return (d.getDayOfWeek().getValue() + 1) % 7;
    }

    /** Saturday-first short weekday names for the heatmap header. */
    public static String[] weekdayHeaders() {
        DateFormatSymbols symbols = DateFormatSymbols.getInstance(locale());
        String[] shortDays = symbols.getShortWeekdays();
        int[] order = {7, 1, 2, 3, 4, 5, 6};
        String[] out = new String[7];
        for (int i = 0; i < 7; i++) {
            String name = shortDays[order[i]];
            if (name == null) {
                name = "";
            }
            name = name.replace(".", "");
            // Arabic day names are already short; cutting them to three letters
            // leaves "الس" for Saturday, which says nothing
            if (!locale().getLanguage().equals("ar") && name.length() > 3) {
                name = name.substring(0, 3);
            }
            out[i] = name;
        }
        return out;
    }

    /** Full weekday names, Saturday first, for the reminder day pickers. */
    public static String[] weekdayNames() {
        DateFormatSymbols symbols = DateFormatSymbols.getInstance(locale());
        String[] longDays = symbols.getWeekdays();
        int[] order = {7, 1, 2, 3, 4, 5, 6};
        String[] out = new String[7];
        for (int i = 0; i < 7; i++) {
            out[i] = longDays[order[i]];
        }
        return out;
    }
}
