// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified;

import java.util.Locale;
import java.util.regex.Pattern;

/** Spelling case never changes the sequence of letters. Cues are for review only. */
final class SpellingCase {
    private SpellingCase() {}

    private static final Pattern ACRONYM = Pattern.compile(
        "缩写|简称|首字母|(?i:\\b(?:abbreviat(?:e|ed|ion)|acronym|initials?)\\b)");
    private static final Pattern NAME = Pattern.compile(
        "品牌|商标|公司|厂商|软件|应用|产品|(?i:\\b(?:app|brand|company|trademark|software|product)\\b)");
    private static final Pattern WORD = Pattern.compile(
        "英文单词|单词|这个词|这个字|拼(?:写|作|一下)|(?i:\\b(?:word|spell|spelling|spelled)\\b)");

    private static final Pattern DIRECT_WORD = Pattern.compile(
        "(?:单词|词语|(?i:\\bword))(?:[\\p{Zs}\\t:：]|是|is){0,8}$");

    static boolean wordPrompt(String before) {
        return DIRECT_WORD.matcher(before).find();
    }

    static boolean named(String context) {
        return NAME.matcher(context).find();
    }

    static boolean acronym(String context) {
        return ACRONYM.matcher(context).find();
    }

    /** Only a literal uppercase run reaching the established joiner can get here. */
    static String name(String raw, String terms, String key, String fallback) {
        if (raw.length() > 192 || !SpokenLetters.mayReview(raw)) return fallback;
        if (acronym(raw)) return null;  // Retain the letters that were heard.
        String name = SpokenForms.distinct(key);
        if (name == null || name.equals(fallback)) return fallback;
        if (terms != null && !terms.isEmpty()) {
            try {
                if (!DictationEditor.termMatches(raw, terms).isEmpty()
                        || !DictationEditor.termMatches(name, terms).isEmpty()) return fallback;
            } catch (IllegalArgumentException badRule) {
                return fallback;
            }
        }
        return name;
    }

    /** Choose one exact-case alternative only on Format. Never infer new letters. */
    static String suggest(String word, String context) {
        if (acronym(context)) return null;
        String key = word.toLowerCase(Locale.ROOT);
        boolean brand = named(context);
        boolean ordinary = WORD.matcher(context).find();
        String name = SpokenForms.brand(key);
        if (brand && name != null) return name.equals(word) ? null : name;
        if (ordinary && !brand && name == null && word.equals(word.toUpperCase(Locale.ROOT))
                && SpokenForms.ordinary(key) && !SpokenLetters.knownReviewName(key)) {
            return key;
        }
        return null;
    }
}
