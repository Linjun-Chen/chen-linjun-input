// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Personal spellings apply only to prose. Approximate matches must pass through review. */
final class VoiceFixes {
    // Only boundaries supplied by the saved spelling are optional. Never guess splits
    // inside a normal word, a run of digits or an all-caps abbreviation.
    private static final String HAN = "([\\u3400-\\u9fff]+)";
    private static final String PRODUCT = "([A-Za-z][A-Za-z0-9]{0,15}(?:[ \\t]+[A-Za-z0-9]{1,15}){0,2})";
    private static final Pattern MIX = Pattern.compile(HAN + "[ \\t]*" + PRODUCT + "|" + PRODUCT + "[ \\t]*" + HAN);

    private static String boundaries(String word) {
        String compact = word.replace(" ", "").replace("\t", "");
        if (compact.length() < 2 || compact.length() > 16) return null;
        StringBuilder out = new StringBuilder();
        char prev = 0;
        boolean split = false;
        int gaps = 0;
        for (int i = 0; i < word.length(); ++i) {
            char ch = word.charAt(i);
            if (ch == ' ' || ch == '\t') {
                split = true;
                continue;
            }
            if (prev != 0 && (split || Character.isDigit(prev) != Character.isDigit(ch)
                    || Character.isLowerCase(prev) && Character.isUpperCase(ch))) {
                if (++gaps > 4) return null;
                out.append("[ \\t]*");
            }
            out.append(ch); // PRODUCT accepts only ASCII letters and digits here.
            prev = ch;
            split = false;
        }
        return out.toString();
    }

    private static boolean possessive(String text, int start, int end) {
        return (start > 0 && "'’".indexOf(text.charAt(start - 1)) >= 0)
            || (end < text.length() && "'’".indexOf(text.charAt(end)) >= 0);
    }
    private static final String CODE = "@#/\\_+=&%~";
    private VoiceFixes() {}

    private static boolean latin(int ch) {
        return Character.isDigit(ch) || Character.UnicodeScript.of(ch) == Character.UnicodeScript.LATIN;
    }

    // A path, email or handle can contain Han before and after the spelling.
    private static boolean tokenChar(int ch) {
        return Character.isLetterOrDigit(ch) || ".:-".indexOf(ch) >= 0;
    }

    private static boolean attached(String text, int at, boolean left) {
        // Bound work on very long paragraphs. Scan through letters toward URL/handle markers.
        for (int n = 0; n < 64 && (left ? at > 0 : at < text.length()); n++) {
            int c = left ? text.codePointBefore(at) : text.codePointAt(at);
            if (CODE.indexOf(c) >= 0) return true;
            if (!tokenChar(c)) break;
            at += (left ? -1 : 1) * Character.charCount(c);
        }
        return false;
    }

    // Check both ends even when the spelling begins or ends with a Han character.
    static boolean protectedAt(String text, int start, int end) {
        if (start > 0) {
            int before = text.codePointBefore(start);
            if (CODE.indexOf(before) >= 0 || before == '.' || before == '-' ||
                    (latin(before) && latin(text.codePointAt(start)))) return true;
        }
        if (end < text.length()) {
            int after = text.codePointAt(end);
            if (CODE.indexOf(after) >= 0 || after == '-' ||
                    (after == '.' && end + 1 < text.length() && Character.isLetterOrDigit(text.codePointAt(end + 1))) ||
                    (latin(after) && latin(text.codePointBefore(end)))) return true;
        }
        return attached(text, start, true) || attached(text, end, false);
    }

    // Avoid '…路路' when the user saved a short form mapping to a longer name.
    static boolean alreadyWritten(String text, int start, int end, String target) {
        if (target.length() < end - start) return false;
        for (int at = Math.max(0, end - target.length()); at <= start; ++at) {
            if (text.startsWith(target, at)) return true;
        }
        return false;
    }

    private static String folded(String s) {
        return s.replace(" ", "").replace("\t", "").toLowerCase(Locale.ROOT);
    }

    static VoicePhraseHints.Suggestion suggest(String text, Map<String, String> rules) {
        if (rules.isEmpty() || text.length() > 16384 || text.length() < 3) return null;
        Map<String, String> targets = new HashMap<>();
        HashSet<String> conflicts = new HashSet<>();
        for (Map.Entry<String, String> pair : rules.entrySet()) {
            String key = folded(pair.getKey());
            String first = targets.putIfAbsent(key, pair.getValue());
            if (first != null && !first.equals(pair.getValue())) conflicts.add(key);
        }
        ArrayList<VoicePhraseHints.Change> options = new ArrayList<>();
        for (Map.Entry<String, String> pair : rules.entrySet()) {
            String heard = pair.getKey(), goal = pair.getValue();
            Matcher parts = MIX.matcher(heard);
            if (!parts.matches() || conflicts.contains(folded(heard)) || rules.containsKey(goal)) continue;
            boolean hanFirst = parts.group(1) != null;
            String han = hanFirst ? parts.group(1) : parts.group(4);
            String word = hanFirst ? parts.group(2) : parts.group(3);
            String letters = boundaries(word);
            if (letters == null) continue;
            if (word.matches("[A-Z]{2,6}")) {
                StringBuilder spaced = new StringBuilder();
                for (int i = 0; i < word.length(); i++) {
                    if (i > 0) spaced.append("[ \\t]+");
                    spaced.append(word.charAt(i));
                }
                letters = "(?:" + word + "|" + spaced + ")";
            }
            String latin = "(?i:" + letters + ")";
            String gap = "[ \\t]*";
            Matcher found = Pattern.compile(hanFirst ? han + gap + latin : latin + gap + han).matcher(text);
            while (found.find()) {
                int a = found.start(), b = found.end();
                String form = found.group();
                if (rules.containsKey(form) || protectedAt(text, a, b) || possessive(text, a, b)
                        || alreadyWritten(text, a, b, goal)) continue;
                // The accepted spelling is formatted once. A second personal rule must not redirect it.
                if (options.size() >= 32) return null;
                options.add(new VoicePhraseHints.Change(a, b, form, goal));
            }
        }
        if (options.isEmpty()) return null;
        options.sort(Comparator.comparingInt((VoicePhraseHints.Change v) -> v.start).thenComparingInt(v -> -v.end));
        ArrayList<VoicePhraseHints.Change> chosen = new ArrayList<>();
        for (VoicePhraseHints.Change option : options) {
            if (!chosen.isEmpty() && chosen.get(chosen.size() - 1).end > option.start) continue;
            chosen.add(option);
            if (chosen.size() == 8) break;
        }
        return new VoicePhraseHints.Suggestion(text, chosen);
    }
}
