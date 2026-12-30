// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Recover a split name for a suggestion only. A surviving lone letter plus a
 * fragment is common in bilingual dictation. Match the same exact letters in a
 * bundled name, never concatenate two ordinary words or correct their sounds.
 */
final class SpellingFragments {
    private SpellingFragments() {}

    private static final String SPACE = "[\\p{Zs}\\t]";
    private static final String LEFT = "(?<![a-zA-Z0-9_\\-])";
    private static final String RIGHT = "(?![a-zA-Z0-9_\\-])";
    private static final Pattern RUN = Pattern.compile(LEFT + "(?:"
        + "[A-Za-z](?:-[A-Za-z]){3,15}+"
        + "|(?:[a-zA-Z]" + SPACE + "{1,4}+){1,8}+([A-Za-z]{3,15}+))" + RIGHT);
    private static final Pattern SINGLE = Pattern.compile(LEFT + "[a-zA-Z]" + RIGHT);
    private static final Pattern CUE = Pattern.compile(
        "(?:查找|搜索|搜一下|找一下|品牌|公司|厂商|软件|应用|产品|安装|下载|打开|查看|文件系统|"
        + "(?i:\\b(?:app|software|product|company|brand|locate|search|lookup|look up|look into|"
        + "install|download|open|find|file system)\\b))"
        + "(?:[\\p{Zs}\\t:：，,]|叫|作|为|是|(?:\\b(?i:for|called|is|named)\\b)){0,10}$");
    private static final Pattern LITERAL = Pattern.compile(
        "[\\r\\n]|横线|连字符|减号|减去|破折|原样|分开写|空格|空白|逐字|照写|"
        + "(?i:\\b(?:hyphens?|dashes|dash|minus|spaces?|spaced|separate|exactly|as[- ]is)\\b)");

    private static String recommend(String prefix, String suffix, String word, String tail) {
        boolean spelling = SpokenLetters.explicitReview(prefix);
        if (tail == null) {
            if (!spelling) return null;
            if (SpellingCase.acronym(prefix + " " + suffix)) return word.toUpperCase(Locale.ROOT);
            String brand = SpellingCase.named(prefix) ? SpokenForms.brand(word) : SpokenForms.distinct(word);
            if (brand != null) return brand;
            String name = SpokenNames.exact(word);
            if (name != null && name.matches("[A-Z]{4,16}")) return name;
            return SpokenForms.ordinary(word) ? word : null;
        }
        if (!spelling && !CUE.matcher(prefix).find()) return null;
        String lower = tail.toLowerCase(Locale.ROOT);
        // "I phone", "a long", and capitalized prose remain two words.
        if (SpokenForms.keepSeparate(lower) || SpokenLetters.knownReviewName(lower)
                || (!tail.equals(lower) && !tail.equals(tail.toUpperCase(Locale.ROOT)))) return null;
        boolean acronym = SpellingCase.acronym(prefix + " " + suffix);
        if (!acronym && (SpellingCase.named(prefix) || CUE.matcher(prefix).find())) {
            String preferred = SpokenForms.brand(word);
            if (preferred != null) return preferred;
        }
        String name = SpokenNames.exact(word);
        if (name != null && name.matches("[A-Z]{4,16}") && !SpokenForms.ordinary(word)) return name;
        return acronym ? null : SpokenForms.brand(word);
    }

    static VoicePhraseHints.Change suggest(String decoder, String joined) {
        if (decoder == null || joined == null || decoder.length() > 192 || joined.length() > 192
                || decoder.length() < 5 || !SpokenLetters.mayReview(decoder)
                || LITERAL.matcher(decoder).find()) return null;
        Matcher m = RUN.matcher(decoder);
        VoicePhraseHints.Change found = null;
        while (m.find()) {
            int start = m.start(), end = m.end();
            String prefix = decoder.substring(0, start), suffix = decoder.substring(end);
            String word = m.group().replaceAll("[\\p{Zs}\\t-]", "").toLowerCase(Locale.ROOT);
            if (word.length() > 16 || !joined.startsWith(prefix) || !joined.endsWith(suffix)
                    || !SpokenLetters.fragmentBoundary(decoder, start, end)
                    || VoiceFixes.protectedAt(decoder, start, end)) continue;
            String next = recommend(prefix, suffix, word, m.group(1));
            if (next == null || !next.equalsIgnoreCase(word)) continue;
            int finish = joined.length() - suffix.length();
            if (found != null || finish <= start || SINGLE.matcher(prefix).find() || SINGLE.matcher(suffix).find()
                    || VoiceFixes.protectedAt(joined, start, finish)) return null;
            String before = joined.substring(start, finish);
            if (!before.matches("[a-zA-Z\\p{Zs}\\t-]+") || before.matches("[a-zA-Z]+")
                    || !before.replaceAll("[\\p{Zs}\\t-]", "").equalsIgnoreCase(next)) return null;
            found = new VoicePhraseHints.Change(start, finish, before, next);
        }
        return found;
    }
}
