package com.studamic.app.ui;

import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import org.junit.Test;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Every language says the same sentence with the same holes in it. A translated line that swaps
 * a %1$s for a %1$d crashes the screen the moment it is shown, and only on that language, so the
 * check lives here instead of in someone's phone.
 */
public class LocalePlaceholdersTest {

    private static final Pattern ENTRY =
            Pattern.compile("<string name=\"([^\"]+)\">(.*?)</string>", Pattern.DOTALL);
    private static final Pattern SLOT = Pattern.compile("%(\\d+)\\$([sd])");

    private static File res(String folder) {
        File direct = new File("src/main/res/" + folder + "/strings.xml");
        if (direct.exists()) {
            return direct;
        }
        return new File("app/src/main/res/" + folder + "/strings.xml");
    }

    private static Map<String, String> read(File file) throws Exception {
        Map<String, String> out = new LinkedHashMap<>();
        String text = new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8);
        Matcher matcher = ENTRY.matcher(text);
        while (matcher.find()) {
            out.put(matcher.group(1), matcher.group(2));
        }
        return out;
    }

    private static Map<Integer, String> slots(String value) {
        Map<Integer, String> out = new LinkedHashMap<>();
        Matcher matcher = SLOT.matcher(value);
        while (matcher.find()) {
            out.put(Integer.parseInt(matcher.group(1)), matcher.group(2));
        }
        return out;
    }

    @Test
    public void everyLanguageUsesTheSamePlaceholderTypes() throws Exception {
        Map<String, String> base = read(res("values"));
        StringBuilder problems = new StringBuilder();
        for (String folder : new String[]{"values-en", "values-fr"}) {
            Map<String, String> other = read(res(folder));
            for (Map.Entry<String, String> entry : other.entrySet()) {
                String source = base.get(entry.getKey());
                if (source == null) {
                    continue;
                }
                Map<Integer, String> want = slots(source);
                Map<Integer, String> got = slots(entry.getValue());
                for (Map.Entry<Integer, String> slot : got.entrySet()) {
                    String expected = want.get(slot.getKey());
                    if (expected != null && !expected.equals(slot.getValue())) {
                        problems.append(folder).append(' ').append(entry.getKey())
                                .append(": %").append(slot.getKey()).append('$')
                                .append(slot.getValue()).append(" where the app passes ")
                                .append(expected).append('\n');
                    }
                }
            }
        }
        assertTrue(problems.toString(), problems.length() == 0);
    }

    @Test
    public void theCardFileAndTheFrenchScreenHaveTheirStrings() throws Exception {
        Map<String, String> fr = read(res("values-fr"));
        for (String name : new String[]{"cards_export", "cards_import", "exam_add_calendar",
                "notif_exam_title", "notif_streak_title", "notif_weekly_title",
                "settings_backup_reminder", "settings_weekly_report"}) {
            if (!fr.containsKey(name)) {
                fail("French is missing " + name);
            }
        }
    }

    @Test
    public void frenchHasNoArabicLeftInItsOwnLines() throws Exception {
        Map<String, String> fr = read(res("values-fr"));
        TreeSet<String> arabic = new TreeSet<>();
        for (Map.Entry<String, String> entry : fr.entrySet()) {
            if (entry.getKey().equals("settings_lang_ar")) {
                continue; // the Arabic language's own name is Arabic in every language
            }
            if (entry.getValue().matches(".*[\\u0600-\\u06FF].*")) {
                arabic.add(entry.getKey());
            }
        }
        assertTrue("French lines still in Arabic: " + arabic, arabic.isEmpty());
    }
}
