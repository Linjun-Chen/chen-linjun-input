// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.regex.Pattern;

/** Turns a second offline transcript into individually reviewable word changes. */
final class MandarinReview {
    private static final int MAX_UNITS = 640;
    private static final int MAX_CHANGE = 6;
    private static final int MAX_SUGGESTIONS = 12;
    private static final String PUNCTUATION = "，、。！？；：,.!?;:’‘“”\"'「」『』…—（）()《》〈〉【】[]·";
    private static final String NUMBERS = "零〇○一二三四五六七八九两兩十百千万亿兆幺壹贰叁肆伍陆柒捌玖拾佰仟貳參萬億廿卅";
    private static final Pattern FORMULA = Pattern.compile("公式|算式|等于|分之|平方|立方|次方|根号|上下标|上标|下标|求导|对数");

    private MandarinReview() {}

    static boolean eligible(String raw) {
        return !FORMULA.matcher(raw).find() && TextUnits.from(raw) != null;
    }

    static VoicePhraseHints.Suggestion suggest(String raw, String heard) {
        if (raw.equals(heard)) return null;
        TextUnits original = TextUnits.from(raw);
        TextUnits alternate = TextUnits.from(heard);
        if (original == null || alternate == null) return null;
        int[][] edits = distances(original.units, alternate.units);
        // Require the two recognizers to agree on most of the passage.
        if (4 * edits[0][0] > Math.max(original.size(), alternate.size())) return null;
        List<VoicePhraseHints.Change> changes = new ArrayList<>();
        int i = 0, j = 0, leftMatches = 0;
        while (i < original.size() || j < alternate.size()) {
            if (original.matches(i, alternate, j)) {
                leftMatches++;
                i++;
                j++;
                continue;
            }
            int from = i, otherFrom = j;
            do {
                int next = edits[i][j] - 1;
                if (i < original.size() && j < alternate.size() && edits[i + 1][j + 1] == next) {
                    i++;
                    j++;
                } else if (i < original.size() && edits[i + 1][j] == next) {
                    i++;
                } else {
                    j++;
                }
            } while ((i < original.size() || j < alternate.size()) && !original.matches(i, alternate, j));

            if (leftMatches >= 2 && original.matches(i, alternate, j) && original.matches(i + 1, alternate, j + 1)) {
                VoicePhraseHints.Change change = change(original, from, i, alternate, otherFrom, j);
                if (change != null) changes.add(change);
                if (changes.size() == MAX_SUGGESTIONS) break;
            }
            leftMatches = 0;
        }
        return changes.isEmpty() ? null : new VoicePhraseHints.Suggestion(raw, changes);
    }

    private static int[][] distances(int[] original, int[] alternate) {
        int m = original.length, n = alternate.length;
        int[][] edits = new int[m + 1][n + 1];
        for (int i = 0; i <= m; i++) edits[i][n] = m - i;
        for (int j = 0; j <= n; j++) edits[m][j] = n - j;
        for (int i = m - 1; i >= 0; i--) {
            for (int j = n - 1; j >= 0; j--) {
                edits[i][j] = original[i] == alternate[j] ? edits[i + 1][j + 1]
                    : 1 + Math.min(edits[i + 1][j + 1], Math.min(edits[i + 1][j], edits[i][j + 1]));
            }
        }
        return edits;
    }

    private static VoicePhraseHints.Change change(TextUnits original, int start, int end,
            TextUnits alternate, int otherStart, int otherEnd) {
        if (Math.max(end - start, otherEnd - otherStart) > MAX_CHANGE
                || !han(original.units[start - 1]) || !han(original.units[end])) return null;
        String before = original.changedText(start, end);
        String after = alternate.changedText(otherStart, otherEnd);
        if (before == null || after == null) return null;
        // Other clauses in the second transcript can contain arithmetic or percentages.
        // Keep any formula wording in the edited clause out of a prose suggestion.
        int otherLeft = alternate.offsets[otherStart - 2];
        int otherRight = alternate.endOf(otherEnd + 1);
        if (FORMULA.matcher(alternate.text.substring(otherLeft, otherRight)).find()) return null;
        int first = original.offsets[start - 1];
        int last = original.endOf(end);
        String labelBefore = original.text.substring(first, last);
        String labelAfter = original.text.substring(first, original.offsets[start])
            + after + original.text.substring(original.offsets[start] + before.length(), last);
        return new VoicePhraseHints.Change(first, last, labelBefore, labelAfter);
    }

    private static boolean han(int codePoint) {
        return Character.UnicodeScript.of(codePoint) == Character.UnicodeScript.HAN;
    }

    private static final class TextUnits {
        final String text;
        final int[] units;
        final int[] offsets;

        private TextUnits(String text, int[] units, int[] offsets) {
            this.text = text;
            this.units = units;
            this.offsets = offsets;
        }

        static TextUnits from(String text) {
            if (text.length() > MAX_UNITS * 4 || text.length() < 7) return null;
            int[] units = new int[MAX_UNITS], offsets = new int[MAX_UNITS];
            int count = 0, chinese = 0;
            for (int offset = 0; offset < text.length();) {
                int codePoint = text.codePointAt(offset);
                if (!Character.isWhitespace(codePoint) && PUNCTUATION.indexOf(codePoint) < 0) {
                    if (count == MAX_UNITS) return null;
                    offsets[count] = offset;
                    units[count++] = codePoint;
                    if (han(codePoint)) chinese++;
                }
                offset += Character.charCount(codePoint);
            }
            if (chinese < 7 || 5 * chinese < 4 * count) return null;
            return new TextUnits(text, Arrays.copyOf(units, count), Arrays.copyOf(offsets, count));
        }

        int size() { return units.length; }

        boolean matches(int at, TextUnits other, int there) {
            return at < size() && there < other.size() && units[at] == other.units[there];
        }

        int endOf(int index) { return offsets[index] + Character.charCount(units[index]); }

        String changedText(int start, int end) {
            if (start == end) return endOf(start - 1) == offsets[start] ? "" : null;
            int offset = offsets[start];
            for (int index = start; index < end; index++) {
                int codePoint = units[index];
                if (offset != offsets[index] || !han(codePoint) || NUMBERS.indexOf(codePoint) >= 0) return null;
                offset += Character.charCount(codePoint);
            }
            return text.substring(offsets[start], offset);
        }
    }
}
