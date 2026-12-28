package com.studamic.app.data;

import java.util.ArrayList;
import java.util.List;

/**
 * The card file: two columns, a card a line. Written the way a spreadsheet writes CSV, so a card
 * that holds a comma, a quote or a line break still comes back exactly as it went out; read back
 * from whatever delimiter the file happens to use, so a deck exported from anywhere else opens.
 */
public final class CardCsv {

    private CardCsv() {
    }

    /** Front and back of one card, as they appear in the file. */
    public static final class Row {
        public final String front;
        public final String back;

        public Row(String front, String back) {
            this.front = front;
            this.back = back;
        }
    }

    public static String write(List<Db.Card> cards) {
        StringBuilder out = new StringBuilder();
        out.append("front,back\n");
        for (Db.Card card : cards) {
            out.append(quote(card.front)).append(',').append(quote(card.back)).append('\n');
        }
        return out.toString();
    }

    private static String quote(String value) {
        String text = value == null ? "" : value;
        boolean needs = text.indexOf(',') >= 0 || text.indexOf('"') >= 0
                || text.indexOf('\n') >= 0 || text.indexOf('\r') >= 0;
        if (!needs) {
            return text;
        }
        return '"' + text.replace("\"", "\"\"") + '"';
    }

    /**
     * Reads the rows of a card file. The delimiter is whichever of comma, semicolon, tab or pipe
     * the first line uses most; a first line that names the columns ("front,back") is a header
     * and is dropped. Rows without both halves are skipped rather than stored as empty cards.
     */
    public static List<Row> parse(String text) {
        List<Row> rows = new ArrayList<>();
        if (text == null || text.isEmpty()) {
            return rows;
        }
        String body = text.startsWith("\uFEFF") ? text.substring(1) : text;
        char delimiter = delimiterOf(body);
        List<List<String>> cells = split(body, delimiter);
        boolean first = true;
        for (List<String> row : cells) {
            if (first) {
                first = false;
                if (isHeader(row)) {
                    continue;
                }
            }
            String front = row.size() > 0 ? row.get(0).trim() : "";
            String back = row.size() > 1 ? row.get(1).trim() : "";
            if (front.isEmpty() || back.isEmpty()) {
                continue;
            }
            rows.add(new Row(front, back));
        }
        return rows;
    }

    private static boolean isHeader(List<String> row) {
        if (row.size() < 2) {
            return false;
        }
        String a = row.get(0).trim().toLowerCase(java.util.Locale.ROOT);
        String b = row.get(1).trim().toLowerCase(java.util.Locale.ROOT);
        return (a.equals("front") || a.equals("question") || a.equals("سؤال")
                || a.equals("الوجه") || a.equals("recto"))
                && (b.equals("back") || b.equals("answer") || b.equals("جواب")
                || b.equals("الإجابة") || b.equals("verso"));
    }

    private static char delimiterOf(String text) {
        int end = text.indexOf('\n');
        String firstLine = end < 0 ? text : text.substring(0, end);
        char best = ',';
        int bestCount = -1;
        for (char candidate : new char[]{',', ';', '\t', '|'}) {
            int count = 0;
            boolean quoted = false;
            for (int i = 0; i < firstLine.length(); i++) {
                char c = firstLine.charAt(i);
                if (c == '"') {
                    quoted = !quoted;
                } else if (c == candidate && !quoted) {
                    count++;
                }
            }
            if (count > bestCount) {
                bestCount = count;
                best = candidate;
            }
        }
        return best;
    }

    /** One pass over the text: quoted cells may hold the delimiter, doubled quotes and newlines. */
    private static List<List<String>> split(String text, char delimiter) {
        List<List<String>> rows = new ArrayList<>();
        List<String> row = new ArrayList<>();
        StringBuilder cell = new StringBuilder();
        boolean quoted = false;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (quoted) {
                if (c == '"') {
                    if (i + 1 < text.length() && text.charAt(i + 1) == '"') {
                        cell.append('"');
                        i++;
                    } else {
                        quoted = false;
                    }
                } else {
                    cell.append(c);
                }
                continue;
            }
            if (c == '"' && cell.length() == 0) {
                quoted = true;
            } else if (c == delimiter) {
                row.add(cell.toString());
                cell.setLength(0);
            } else if (c == '\n') {
                row.add(cell.toString());
                cell.setLength(0);
                rows.add(row);
                row = new ArrayList<>();
            } else if (c != '\r') {
                cell.append(c);
            }
        }
        if (cell.length() > 0 || !row.isEmpty()) {
            row.add(cell.toString());
            rows.add(row);
        }
        return rows;
    }
}
